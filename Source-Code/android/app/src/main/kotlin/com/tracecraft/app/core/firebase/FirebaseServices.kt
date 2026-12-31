package com.tracecraft.app.core.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.storage.FirebaseStorage

class FirebaseServices(context: Context) {
    private val appContext = context.applicationContext
    private val firebaseApp: FirebaseApp? by lazy {
        FirebaseApp.getApps(appContext).firstOrNull() ?: FirebaseApp.initializeApp(appContext)
    }

    val isConfigured: Boolean
        get() = firebaseApp != null

    fun requireApp(): FirebaseApp =
        firebaseApp ?: throw FirebaseConfigurationException()

    fun requireAuth(): FirebaseAuth = FirebaseAuth.getInstance(requireApp())

    fun requireFirestore(): FirebaseFirestore = FirebaseFirestore.getInstance(requireApp())

    fun requireStorage(): FirebaseStorage = FirebaseStorage.getInstance(requireApp())

    fun requireFunctions(): FirebaseFunctions = FirebaseFunctions.getInstance(requireApp())

    fun requireMessaging(): FirebaseMessaging {
        requireApp()
        return FirebaseMessaging.getInstance()
    }
}

class FirebaseConfigurationException : IllegalStateException(
    "Firebase is not configured. Add google-services.json for this Android app.",
)
