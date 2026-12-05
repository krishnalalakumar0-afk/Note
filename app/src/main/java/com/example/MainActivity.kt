package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.FolioNoteWorkspace
import com.example.ui.theme.FolioNoteTheme
import com.example.viewmodel.NotebookViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: NotebookViewModel = viewModel()
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            FolioNoteTheme(themeMode = themeMode) {
                FolioNoteWorkspace(viewModel = viewModel)
            }
        }
    }
}
