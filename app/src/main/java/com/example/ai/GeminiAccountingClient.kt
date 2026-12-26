package com.example.ai

import android.util.Base64
import com.example.data.AiParsedEntry
import com.example.data.OcrLineItem
import com.example.data.PaymentMethod
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class GeminiAccountingClient {
    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val endpoint =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent"

    suspend fun parseBanglaStatement(
        apiKey: String,
        statement: String
    ): Result<AiParsedEntry> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalStateException("সেটিংস থেকে আপনার Gemini API Key সেট করুন")
            }
            if (statement.isBlank()) {
                throw IllegalArgumentException("অনুগ্রহ করে হিসাবের কথা লিখুন বা বলুন")
            }

            val prompt = """
                You are an accounting parser for a Bangladeshi retail shop POS app called Amar Dokan Pro.
                Parse this Bangla/English/Banglish statement into a single strict JSON object ONLY (no markdown, no explanation):
                Statement: "$statement"

                JSON schema:
                {
                  "entryType": "SALE" | "DUE_ADD" | "COLLECTION" | "EXPENSE" | "UNKNOWN",
                  "customerOrTitle": "person name or expense title in Bangla",
                  "itemName": "product name if sale, else empty string",
                  "qty": integer >= 1,
                  "amount": number (total BDT),
                  "paymentMethod": "CASH" | "BKASH" | "NAGAD" | "BANK" | "DUE",
                  "category": "short Bangla category like সাধারণ, চা-নাস্তা, বিদ্যুৎ, ভাড়া, মোবাইল",
                  "note": "original short summary in Bangla"
                }

                Examples:
                "রহিমের নামে ৫০০ টাকা বাকি লেখো" -> entryType="DUE_ADD", customerOrTitle="রহিম", amount=500, paymentMethod="DUE"
                "২টা চার্জার ৭০০ টাকা ক্যাশ বিক্রি" -> entryType="SALE", itemName="চার্জার", qty=2, amount=700, paymentMethod="CASH"
                "করিম ৩০০ টাকা বাকি পরিশোধ করেছে বিকাশে" -> entryType="COLLECTION", customerOrTitle="করিম", amount=300, paymentMethod="BKASH"
                "বিদ্যুৎ বিল ১২০০ টাকা খরচ" -> entryType="EXPENSE", customerOrTitle="বিদ্যুৎ বিল", amount=1200, paymentMethod="CASH", category="বিদ্যুৎ"
            """.trimIndent()

            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val text = executeGeminiCall(cleanKey, payload)
            val json = extractJsonObject(text)

            AiParsedEntry(
                entryType = json.optString("entryType", "UNKNOWN").uppercase(),
                customerOrTitle = json.optString("customerOrTitle", ""),
                itemName = json.optString("itemName", ""),
                qty = json.optInt("qty", 1).coerceAtLeast(1),
                amount = json.optDouble("amount", 0.0).coerceAtLeast(0.0),
                paymentMethod = PaymentMethod.fromCode(json.optString("paymentMethod", "CASH")),
                category = json.optString("category", "সাধারণ").ifBlank { "সাধারণ" },
                note = json.optString("note", statement)
            )
        }
    }

    suspend fun extractMemoItemsFromImage(
        apiKey: String,
        imageBytes: ByteArray,
        mimeType: String = "image/jpeg"
    ): Result<List<OcrLineItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) {
                throw IllegalStateException("সেটিংস থেকে আপনার Gemini API Key সেট করুন")
            }

            val base64 = Base64.encodeToString(imageBytes, Base64.NO_WRAP)
            val prompt = """
                Read this wholesale purchase memo/invoice photo (Bangla or English handwritten or printed).
                Extract every product line item as a strict JSON array ONLY (no markdown).
                Each object must have:
                {
                  "name": "product name",
                  "qty": integer >= 1,
                  "buyPrice": number (unit purchase price in BDT; if only line total is shown, divide by qty),
                  "sellPrice": number (suggested selling price, default 0 if unknown),
                  "barcode": "",
                  "category": "সাধারণ"
                }
                If nothing readable is found, return [].
            """.trimIndent()

            val payload = JSONObject().apply {
                put("contents", JSONArray().apply {
                    put(JSONObject().apply {
                        put("parts", JSONArray().apply {
                            put(JSONObject().put("text", prompt))
                            put(JSONObject().put("inlineData", JSONObject().apply {
                                put("mimeType", mimeType)
                                put("data", base64)
                            }))
                        })
                    })
                })
                put("generationConfig", JSONObject().apply {
                    put("temperature", 0.1)
                    put("responseMimeType", "application/json")
                })
            }

            val text = executeGeminiCall(cleanKey, payload)
            val array = extractJsonArray(text)
            val items = mutableListOf<OcrLineItem>()
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                if (name.isEmpty()) continue
                val buy = obj.optDouble("buyPrice", 0.0).coerceAtLeast(0.0)
                val sell = obj.optDouble("sellPrice", 0.0).coerceAtLeast(0.0)
                items.add(
                    OcrLineItem(
                        name = name,
                        qty = obj.optInt("qty", 1).coerceAtLeast(1),
                        buyPrice = buy,
                        sellPrice = if (sell > 0) sell else buy,
                        barcode = obj.optString("barcode", ""),
                        category = obj.optString("category", "সাধারণ").ifBlank { "সাধারণ" },
                        selected = true
                    )
                )
            }
            items
        }
    }

    private fun executeGeminiCall(apiKey: String, payload: JSONObject): String {
        val request = Request.Builder()
            .url("$endpoint?key=$apiKey")
            .post(payload.toString().toRequestBody(jsonMediaType))
            .build()

        val response = try {
            client.newCall(request).execute()
        } catch (_: java.net.UnknownHostException) {
            throw IllegalStateException("ইন্টারনেট সংযোগ নেই — অফলাইন POS চালু আছে")
        } catch (_: java.net.SocketTimeoutException) {
            throw IllegalStateException("সার্ভার থেকে উত্তর আসতে দেরি হচ্ছে — অফলাইন POS চালু আছে")
        } catch (e: java.io.IOException) {
            throw IllegalStateException("নেটওয়ার্ক ত্রুটি — অফলাইন POS চালু আছে (${e.localizedMessage ?: ""})")
        }
        response.use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val message = runCatching {
                    JSONObject(bodyStr).optJSONObject("error")?.optString("message")
                }.getOrNull().orEmpty()
                throw IllegalStateException(
                    if (message.isNotBlank()) "Gemini API ত্রুটি: $message"
                    else "Gemini API কল ব্যর্থ হয়েছে (কোড ${response.code})"
                )
            }

            val root = JSONObject(bodyStr)
            val candidates = root.optJSONArray("candidates")
                ?: throw IllegalStateException("Gemini থেকে কোনো উত্তর পাওয়া যায়নি")
            val first = candidates.optJSONObject(0)
                ?: throw IllegalStateException("Gemini থেকে কোনো উত্তর পাওয়া যায়নি")
            val parts = first.optJSONObject("content")?.optJSONArray("parts")
                ?: throw IllegalStateException("উত্তরের ফরম্যাট অসম্পূর্ণ")

            // Thought-part filtering for gemini-2.5-flash thinking responses
            val nonThoughtTexts = mutableListOf<String>()
            for (i in 0 until parts.length()) {
                val part = parts.optJSONObject(i) ?: continue
                if (part.optBoolean("thought", false)) continue
                val txt = part.optString("text", "")
                if (txt.isNotBlank()) nonThoughtTexts.add(txt)
            }
            val result = nonThoughtTexts.joinToString("\n").trim()
            if (result.isEmpty()) throw IllegalStateException("খালি উত্তর এসেছে")
            return result
        }
    }

    private fun extractJsonObject(raw: String): JSONObject {
        val cleaned = raw
            .replace(Regex("```json", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        val slice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        return JSONObject(slice)
    }

    private fun extractJsonArray(raw: String): JSONArray {
        val cleaned = raw
            .replace(Regex("```json", RegexOption.IGNORE_CASE), "")
            .replace("```", "")
            .trim()
        val start = cleaned.indexOf('[')
        val end = cleaned.lastIndexOf(']')
        val slice = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
        return JSONArray(slice)
    }
}
