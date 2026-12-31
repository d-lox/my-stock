package com.mystock.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.mystock.app.ui.MyStockApp
import com.mystock.app.viewmodel.MyStockViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MyStockViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { MyStockApp(viewModel) }
    }
}

@Preview(showBackground = true)
@Composable
private fun MyStockPreview() {
    androidx.compose.material3.Text("MyStock")
}
