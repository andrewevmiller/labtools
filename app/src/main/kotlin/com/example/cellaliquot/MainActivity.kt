package com.example.cellaliquot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cellaliquot.data.DataStoreSettingsStore
import com.example.cellaliquot.ui.AliquotApp
import com.example.cellaliquot.ui.ContactSheetTheme

/** Single activity: hosts the Compose UI and the one ViewModel. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val store = DataStoreSettingsStore(applicationContext)
        setContent {
            ContactSheetTheme {
                val vm: AliquotViewModel = viewModel(factory = viewModelFactory { initializer { AliquotViewModel(store) } })
                AliquotApp(vm)
            }
        }
    }
}
