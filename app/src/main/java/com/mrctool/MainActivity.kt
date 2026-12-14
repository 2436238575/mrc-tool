package com.mrctool

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mrctool.ui.MrcToolApp
import com.mrctool.ui.main.MainViewModel
import com.mrctool.ui.theme.MrcToolTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as MrcApplication).container
        setContent {
            MrcToolTheme {
                val mainViewModel: MainViewModel = viewModel(
                    factory = MainViewModel.factory(container),
                )
                MrcToolApp(mainViewModel)
            }
        }
    }
}
