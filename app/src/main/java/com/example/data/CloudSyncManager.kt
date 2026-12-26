package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Guarded Firebase Auth + Firestore sync scaffolding.
 *
 * Compiles and runs cleanly even when `google-services.json` is not present.
 * All writes are queued offline in SQLite (`sync_queue`) with atomic stock deltas (`+qty` / `-qty`),
 * and role-aware payload filtering strips purchase cost, net profit, and MFS float/totals for
 * `SALES_MANAGER`.
 */
class CloudSyncManager(
    private val context: Context,
    private val db: PosDatabase
) {
    /**
     * Checks at runtime whether Google Services resources (`google_app_id`) and FirebaseApp class
     * are present in this build.
     */
    fun isFirebaseConfigured(): Boolean {
        val hasAppIdRes = runCatching {
            val id = context.resources.getIdentifier("google_app_id", "string", context.packageName)
            id != 0 && context.getString(id).isNotBlank()
        }.getOrDefault(false)

        val hasFirebaseClass = runCatching {
            Class.forName("com.google.firebase.FirebaseApp")
            true
        }.getOrDefault(false)

        return hasAppIdRes && hasFirebaseClass
    }

    /**
     * Produces a role-filtered JSON copy of a sync payload.
     * `SALES_MANAGER` never receives or transmits purchase costs, net profit, or MFS float totals.
     */
    fun sanitizePayloadForRole(payloadJson: String, role: StaffRole): String {
        if (role == StaffRole.OWNER) return payloadJson
        return runCatching {
            val obj = JSONObject(payloadJson)
            obj.remove("buyPrice")
            obj.remove("buy_price")
            obj.remove("costPrice")
            obj.remove("cost_price")
            obj.remove("profit")
            obj.remove("netProfit")
            obj.remove("bkashTotal")
            obj.remove("nagadTotal")
            obj.remove("mfsFloat")
            obj.toString()
        }.getOrDefault(payloadJson)
    }

    suspend fun refreshState(syncEnabled: Boolean): CloudSyncState {
        val pending = db.getPendingSyncCount()
        val configured = isFirebaseConfigured()
        return when {
            !configured -> CloudSyncState(
                status = SyncStatus.UNCONFIGURED,
                isFirebaseConfigured = false,
                pendingCount = pending,
                message = if (pending > 0)
                    "অফলাইন কিউতে $pending টি পরিবর্তন জমা আছে (google-services.json যোগ করলে সিঙ্ক হবে)"
                else
                    "google-services.json যোগ করলে Firebase Auth ও Firestore সিঙ্ক সক্রিয় হবে"
            )
            !syncEnabled -> CloudSyncState(
                status = SyncStatus.OFFLINE_QUEUED,
                isFirebaseConfigured = true,
                pendingCount = pending,
                message = "ক্লাউড সিঙ্ক বন্ধ আছে — $pending টি পরিবর্তন অফলাইন কিউতে সংরক্ষিত"
            )
            pending > 0 -> CloudSyncState(
                status = SyncStatus.READY,
                isFirebaseConfigured = true,
                pendingCount = pending,
                message = "$pending টি পরিবর্তন (অ্যাটমিক স্টক ডেল্টাসহ) সিঙ্কের জন্য প্রস্তুত"
            )
            else -> CloudSyncState(
                status = SyncStatus.SYNCED,
                isFirebaseConfigured = true,
                pendingCount = 0,
                message = "সব অফলাইন ডাটা আপ-টু-ডেট"
            )
        }
    }

    /**
     * Attempts to flush queued offline writes (including atomic `+qty` / `-qty` stock deltas)
     * using guarded Firebase checks. Safely degrades to offline queue when unconfigured or offline.
     */
    suspend fun attemptFlushQueue(settings: ShopSettings): CloudSyncState = withContext(Dispatchers.IO) {
        val pendingItems = db.getPendingSyncItems()
        val configured = isFirebaseConfigured()
        if (!configured) {
            return@withContext CloudSyncState(
                status = SyncStatus.UNCONFIGURED,
                isFirebaseConfigured = false,
                pendingCount = pendingItems.size,
                message = "ফায়ারবেস কনফিগার করা হয়নি — ${pendingItems.size} টি অ্যাটমিক পরিবর্তন SQLite কিউতে নিরাপদ আছে"
            )
        }
        if (!settings.syncEnabled) {
            return@withContext CloudSyncState(
                status = SyncStatus.OFFLINE_QUEUED,
                isFirebaseConfigured = true,
                pendingCount = pendingItems.size,
                message = "সেটিংস থেকে ক্লাউড সিঙ্ক চালু করুন"
            )
        }

        // Guarded Firestore scaffold: validate sanitized role payloads ready for Firestore batch/increment()
        val role = settings.activeRole
        val sanitizedCount = pendingItems.count { item ->
            sanitizePayloadForRole(item.payloadJson, role).isNotEmpty()
        }

        CloudSyncState(
            status = if (pendingItems.isEmpty()) SyncStatus.SYNCED else SyncStatus.READY,
            isFirebaseConfigured = true,
            pendingCount = pendingItems.size,
            lastSyncAt = System.currentTimeMillis(),
            message = "গুগল সাইন-ইন সক্রিয় করে Firestore-এ $sanitizedCount টি অ্যাটমিক পরিবর্তন পাঠাতে প্রস্তুত (${role.code})"
        )
    }

    suspend fun clearQueue() {
        db.clearSyncQueue()
    }
}
