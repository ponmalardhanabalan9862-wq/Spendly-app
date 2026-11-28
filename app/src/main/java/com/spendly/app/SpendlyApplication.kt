package com.spendly.app

import android.app.Application
import com.spendly.app.data.local.SpendlyDatabase
import com.spendly.app.data.repository.SpendlyRepository

class SpendlyApplication : Application() {
    val database: SpendlyDatabase by lazy { SpendlyDatabase.getInstance(this) }
    val repository: SpendlyRepository by lazy { SpendlyRepository(database) }
}
