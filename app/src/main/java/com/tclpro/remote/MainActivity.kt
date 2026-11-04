package com.tclpro.remote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.tclpro.remote.ui.TclApp
import com.tclpro.remote.ui.TclTheme

class MainActivity : ComponentActivity() {
    private val vm: TvViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TclTheme { TclApp(vm) } }
    }

    override fun onResume() {
        super.onResume()
        // Si la conexión se cayó mientras la app estaba en segundo plano, reconecta.
        if (!vm.state.value.let { it.kind == Kind.ON || it.kind == Kind.CONNECTING }) vm.connect()
    }
}
