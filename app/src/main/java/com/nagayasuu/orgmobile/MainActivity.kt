package com.nagayasuu.orgmobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.nagayasuu.orgmobile.di.AppContainer
import com.nagayasuu.orgmobile.ui.note.NoteScreen
import com.nagayasuu.orgmobile.ui.note.NoteViewModel
import com.nagayasuu.orgmobile.ui.theme.OrgMobileTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.light(0, 0)
        enableEdgeToEdge(bars, bars)
        val provider = ViewModelProvider(this, AppContainer.factory)
        setContent {
            OrgMobileTheme { NoteScreen(provider[NoteViewModel::class.java]) }
        }
    }
}
