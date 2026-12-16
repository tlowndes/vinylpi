package com.tlowndes.vinylpi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.tlowndes.vinylpi.ui.theme.Base
import com.tlowndes.vinylpi.ui.theme.VinylPiTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            VinylPiTheme {
                Placeholder()
            }
        }
    }
}

// Phase 1 placeholder. Player, now playing and the rest arrive in later PRs.
@Composable
private fun Placeholder() {
    Box(
        modifier = Modifier.fillMaxSize().background(Base),
        contentAlignment = Alignment.Center,
    ) {
        Text("Vinyl Pi")
    }
}
