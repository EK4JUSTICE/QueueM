package com.example.queuem.data.repository

import com.example.queuem.data.model.QueueRequest
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

class QueueRepository(
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance("queuem"),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    init {
        // Enable logging to debug connection issues
        FirebaseFirestore.setLoggingEnabled(true)
        // Ensure network is enabled
        firestore.enableNetwork()
    }
    // This must match the queue ID: lvQxK8NHxMGULwNAARrs
    private val QUEUE_ID = "lvQxK8NHxMGULwNAARrs"

    suspend fun getInstitutions(): Result<List<com.example.queuem.ui.theme.Institute.Institution>> {
        return try {
            // Attempt to get from cache first to save quota
            val snapshot = try {
                firestore.collection("institutions").get(com.google.firebase.firestore.Source.CACHE).await()
            } catch (e: Exception) {
                firestore.collection("institutions").get(com.google.firebase.firestore.Source.SERVER).await()
            }
            
            val institutions = snapshot.documents.mapNotNull { doc ->
                com.example.queuem.ui.theme.Institute.Institution(
                    id = doc.id,
                    name = doc.getString("name") ?: "",
                    type = doc.getString("type") ?: "",
                    distance = doc.getString("distance") ?: "Unknown"
                )
            }
            
            if (institutions.isEmpty() && snapshot.metadata.isFromCache) {
                // If cache was empty, try server
                return getInstitutionsFromServer()
            }
            
            if (institutions.isEmpty()) {
                return Result.success(getFallbackInstitutions())
            }
            
            Result.success(institutions)
        } catch (e: Exception) {
            Result.success(getFallbackInstitutions())
        }
    }

    private suspend fun getInstitutionsFromServer(): Result<List<com.example.queuem.ui.theme.Institute.Institution>> {
        return try {
            val snapshot = firestore.collection("institutions").get(com.google.firebase.firestore.Source.SERVER).await()
            val institutions = snapshot.documents.mapNotNull { doc ->
                com.example.queuem.ui.theme.Institute.Institution(
                    id = doc.id,
                    name = doc.getString("name") ?: "",
                    type = doc.getString("type") ?: "",
                    distance = doc.getString("distance") ?: "Unknown"
                )
            }
            Result.success(if (institutions.isEmpty()) getFallbackInstitutions() else institutions)
        } catch (e: Exception) {
            Result.success(getFallbackInstitutions())
        }
    }

    private fun getFallbackInstitutions() = listOf(
        com.example.queuem.ui.theme.Institute.Institution("1", "Bank A - Uptown", "Banking", "0.8 km"),
        com.example.queuem.ui.theme.Institute.Institution("2", "Clinic B", "Medical", "1.5 km"),
        com.example.queuem.ui.theme.Institute.Institution("3", "Government Office C", "Government", "2.1 km"),
        com.example.queuem.ui.theme.Institute.Institution("4", "Post Office D", "Government", "3.0 km")
    )

    suspend fun getServices(institutionId: String): Result<List<com.example.queuem.ui.theme.Service.Service>> {
        return try {
            // Attempt cache first
            val snapshot = try {
                firestore.collection("institutions")
                    .document(institutionId)
                    .collection("services")
                    .get(com.google.firebase.firestore.Source.CACHE)
                    .await()
            } catch (e: Exception) {
                firestore.collection("institutions")
                    .document(institutionId)
                    .collection("services")
                    .get(com.google.firebase.firestore.Source.SERVER)
                    .await()
            }

            val services = snapshot.documents.mapNotNull { doc ->
                com.example.queuem.ui.theme.Service.Service(
                    id = doc.id,
                    name = doc.getString("name") ?: "",
                    description = doc.getString("description") ?: ""
                )
            }
            
            if (services.isEmpty() && snapshot.metadata.isFromCache) {
                return getServicesFromServer(institutionId)
            }
            
            if (services.isEmpty()) {
                return Result.success(getFallbackServices(institutionId))
            }
            
            Result.success(services)
        } catch (e: Exception) {
            Result.success(getFallbackServices(institutionId))
        }
    }

    private suspend fun getServicesFromServer(institutionId: String): Result<List<com.example.queuem.ui.theme.Service.Service>> {
        return try {
            val snapshot = firestore.collection("institutions")
                .document(institutionId)
                .collection("services")
                .get(com.google.firebase.firestore.Source.SERVER)
                .await()
            val services = snapshot.documents.mapNotNull { doc ->
                com.example.queuem.ui.theme.Service.Service(
                    id = doc.id,
                    name = doc.getString("name") ?: "",
                    description = doc.getString("description") ?: ""
                )
            }
            Result.success(if (services.isEmpty()) getFallbackServices(institutionId) else services)
        } catch (e: Exception) {
            Result.success(getFallbackServices(institutionId))
        }
    }

    private fun getFallbackServices(institutionId: String) = when (institutionId) {
        "1" -> listOf(
            com.example.queuem.ui.theme.Service.Service("s1", "General Inquiry", "General banking services"),
            com.example.queuem.ui.theme.Service.Service("s2", "Teller", "Cash deposits and withdrawals"),
            com.example.queuem.ui.theme.Service.Service("s3", "Customer Service", "Account issues and inquiries")
        )
        "2" -> listOf(
            com.example.queuem.ui.theme.Service.Service("s4", "General Consultation", "Regular check-up"),
            com.example.queuem.ui.theme.Service.Service("s5", "Emergency", "Immediate medical attention"),
            com.example.queuem.ui.theme.Service.Service("s6", "Pharmacy", "Pick up prescribed medicine")
        )
        "3" -> listOf(
            com.example.queuem.ui.theme.Service.Service("s7", "Permit Application", "Apply for new permits"),
            com.example.queuem.ui.theme.Service.Service("s8", "Document Verification", "Verify official documents")
        )
        "4" -> listOf(
            com.example.queuem.ui.theme.Service.Service("s9", "Parcel Pickup", "Collect incoming parcels"),
            com.example.queuem.ui.theme.Service.Service("s10", "Mail Service", "Send letters and packages")
        )
        else -> listOf(
            com.example.queuem.ui.theme.Service.Service("s0", "General Service", "Standard service inquiry")
        )
    }

    suspend fun joinQueue(locationName: String, serviceName: String, currentLocation: String): Result<String> {
        return try {
            val user = auth.currentUser ?: return Result.failure(Exception("User not logged in"))
            
            // Fetch full user details from Firestore with a fallback
            val username = try {
                val userDoc = firestore.collection("users").document(user.uid).get().await()
                userDoc.getString("username") ?: "Unknown"
            } catch (e: Exception) {
                "User"
            }

            val ticketData = hashMapOf(
                "user_id" to user.uid,
                "user_name" to (user.displayName ?: "User"),
                "username" to username,
                "user_location" to currentLocation,
                "status" to "pending",
                "created_at" to com.google.firebase.firestore.FieldValue.serverTimestamp(),
                "location_name" to locationName,
                "service_name" to serviceName
            )

            val documentRef = firestore.collection("queues")
                .document(QUEUE_ID)
                .collection("tickets")
                .add(ticketData)
                .await()
            Result.success(documentRef.id)
        } catch (e: Exception) {
            android.util.Log.e("QueueRepository", "Join queue error: ${e.message}")
            Result.failure(e)
        }
    }

    fun getActiveRequest(): Flow<QueueRequest?> = callbackFlow {
        val user = auth.currentUser
        if (user == null) {
            trySend(null)
            close()
            return@callbackFlow
        }

        var registration: com.google.firebase.firestore.ListenerRegistration? = null

        // Helper function to setup listener, allows for fallback if index is missing
        fun setupListener(useFallback: Boolean = false) {
            registration?.remove()
            
            val query = if (useFallback) {
                android.util.Log.w("QueueRepository", "Using fallback query (no composite index required)")
                firestore.collection("queues")
                    .document(QUEUE_ID)
                    .collection("tickets")
                    .whereEqualTo("user_id", user.uid)
            } else {
                android.util.Log.d("QueueRepository", "Starting optimized snapshot listener for user: ${user.uid}")
                firestore.collection("queues")
                    .document(QUEUE_ID)
                    .collection("tickets")
                    .whereEqualTo("user_id", user.uid)
                    .whereIn("status", listOf("pending", "waiting", "serving", "approved", "active"))
                    .orderBy("created_at", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(1)
            }

            registration = query.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    android.util.Log.e("QueueRepository", "Firestore error: ${error.message}")
                    // If error is due to missing index, fallback to a simpler query
                    if (error.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.FAILED_PRECONDITION && !useFallback) {
                        android.util.Log.e("QueueRepository", "Index missing? Attempting fallback query...")
                        setupListener(useFallback = true)
                    }
                    return@addSnapshotListener
                }
                
                val docs = snapshot?.documents ?: emptyList()
                val activeDoc = if (useFallback) {
                    // Manual filter and sort for fallback to avoid requiring composite index
                    docs.filter { doc ->
                        val status = doc.getString("status") ?: ""
                        status in listOf("pending", "waiting", "serving", "approved", "active")
                    }.sortedByDescending { it.getTimestamp("created_at") }
                     .firstOrNull()
                } else {
                    docs.firstOrNull()
                }

                if (activeDoc == null) {
                    android.util.Log.d("QueueRepository", "No active tickets found")
                    trySend(null)
                    return@addSnapshotListener
                }

                try {
                    val request = activeDoc.toObject(QueueRequest::class.java)?.apply { 
                        id = activeDoc.id 
                    }
                    
                    // Fallback manual field checks
                    if (request?.ticketNumber == null) {
                        request?.ticketNumber = (activeDoc.get("ticket_number") ?: activeDoc.get("ticketNumber"))?.toString()
                    }
                    
                    android.util.Log.d("QueueRepository", "Emitting active ticket: ${request?.id}, status=${request?.status}, ticket=${request?.ticketNumber}")
                    trySend(request)
                } catch (e: Exception) {
                    android.util.Log.e("QueueRepository", "Error parsing ticket: ${e.message}")
                    val fallback = QueueRequest(
                        id = activeDoc.id,
                        userId = activeDoc.getString("user_id") ?: "",
                        status = activeDoc.getString("status") ?: "pending",
                        ticketNumber = (activeDoc.get("ticket_number") ?: activeDoc.get("ticketNumber"))?.toString(),
                        locationName = activeDoc.getString("location_name") ?: "",
                        serviceName = activeDoc.getString("service_name") ?: ""
                    )
                    trySend(fallback)
                }
            }
        }

        setupListener()

        awaitClose { 
            android.util.Log.d("QueueRepository", "Closing snapshot listener")
            registration?.remove() 
        }
    }

    suspend fun leaveQueue(requestId: String): Result<Unit> {
        return try {
            firestore.collection("queues")
                .document(QUEUE_ID)
                .collection("tickets")
                .document(requestId)
                .update("status", "cancelled")
                .await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
