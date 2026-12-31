package com.mystock.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.mystock.app.ui.MyStockApp
import com.mystock.app.viewmodel.MyStockViewModel

class MainActivity : ComponentActivity() {
    companion object {
        const val EXTRA_CRASH_REPORT = "mystock_crash_report"
    }

    private val viewModel: MyStockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val crashReport = intent.getStringExtra(EXTRA_CRASH_REPORT)
        setContent { MyStockApp(viewModel, crashReport) }
    }
}
