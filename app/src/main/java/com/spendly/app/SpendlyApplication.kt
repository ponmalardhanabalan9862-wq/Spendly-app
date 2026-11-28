package com.spendly.app

import android.app.Application
import com.google.firebase.firestore.FirebaseFirestore
import com.spendly.app.data.repository.SpendlyRepository

class SpendlyApplication : Application() {
    val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
    }

    val repository: SpendlyRepository by lazy {
        SpendlyRepository(firestore)
    }
}
