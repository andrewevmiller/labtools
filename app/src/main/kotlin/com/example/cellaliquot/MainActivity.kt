package com.example.cellaliquot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.example.cellaliquot.shell.AppContainer
import com.example.cellaliquot.shell.LabToolsApp
import com.example.labtools.core.ui.LabToolsTheme

/** Single activity: hosts the LabTools shell (home grid, tools, settings, log). */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer.create(applicationContext)
        setContent {
            LabToolsTheme {
                LabToolsApp(container)
            }
        }
    }
}
