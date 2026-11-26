package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AppThemeMode
import com.example.data.DataEntryDraftCache
import com.example.data.FindingRepository
import com.example.data.FirestoreProvider
import com.example.data.ThemePreferences
import com.example.ui.auth.AuthScreen
import com.example.ui.punchlist.PunchlistScreen
import com.example.ui.punchlist.PunchlistViewModel
import com.example.ui.theme.GarbaPunchlistTheme
import com.example.util.NetworkConnectivityMonitor
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    private val themePreferences by lazy(LazyThreadSafetyMode.NONE) {
        ThemePreferences(applicationContext)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeMode by themePreferences.themeMode.collectAsStateWithLifecycle()

            GarbaPunchlistTheme(themeMode = themeMode) {
                AppContent(
                    themeMode = themeMode,
                    onThemeModeChange = themePreferences::setThemeMode,
                )
            }
        }
    }
}

@Composable
fun AppContent(
    themeMode: AppThemeMode,
    onThemeModeChange: (AppThemeMode) -> Unit,
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            themeMode = themeMode,
            onThemeModeChange = onThemeModeChange,
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            },
        )
    } else {
        val uid = user.uid
        key(uid) {
            val viewModel: PunchlistViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val db = FirestoreProvider.getDatabase(app)
                        val connectivityMonitor = NetworkConnectivityMonitor(app)
                        PunchlistViewModel(
                            repository = FindingRepository(
                                db = db,
                                connectivityMonitor = connectivityMonitor,
                            ),
                            currentUserId = uid,
                            connectivityMonitor = connectivityMonitor,
                            draftCache = DataEntryDraftCache(app),
                        )
                    }
                },
            )
            PunchlistScreen(
                viewModel = viewModel,
                userEmail = user.email,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                onSignedOut = {
                    currentUser = Firebase.auth.currentUser
                },
            )
        }
    }
}
