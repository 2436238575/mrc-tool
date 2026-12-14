package org.example.mirrorchyan_ops

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import org.example.mirrorchyan_ops.ui.MrcToolApp
import org.example.mirrorchyan_ops.ui.main.MainViewModel
import org.example.mirrorchyan_ops.ui.theme.MrcToolTheme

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
