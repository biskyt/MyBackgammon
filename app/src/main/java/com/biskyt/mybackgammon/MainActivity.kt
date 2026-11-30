package com.biskyt.mybackgammon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.biskyt.mybackgammon.core.SecureDice
import com.biskyt.mybackgammon.data.MatchStore
import com.biskyt.mybackgammon.data.Settings
import com.biskyt.mybackgammon.ui.AppRoot
import com.biskyt.mybackgammon.ui.GameViewModel

class MainActivity : ComponentActivity() {
    private val vm: GameViewModel by viewModels { factory() }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { AppRoot(vm) }
    }

    override fun onStop() {
        super.onStop()
        vm.saveNow()
    }

    private fun factory(): ViewModelProvider.Factory = viewModelFactory {
        initializer { GameViewModel(MatchStore(filesDir), Settings(applicationContext), SecureDice()) }
    }
}
