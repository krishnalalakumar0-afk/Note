package com.example

import android.app.Application
import com.example.data.NotebookRepository
import com.example.data.local.FolioDatabase
import com.example.data.local.LocalImageStore
import com.example.data.local.PreferencesStore

class FolioNoteApp : Application() {
    val database: FolioDatabase by lazy { FolioDatabase.getInstance(this) }
    val preferencesStore: PreferencesStore by lazy { PreferencesStore(this) }
    val localImageStore: LocalImageStore by lazy { LocalImageStore(this) }
    val repository: NotebookRepository by lazy {
        NotebookRepository(database.notebookDao(), preferencesStore)
    }
}
