package com.courieriot.frontier

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.courieriot.frontier.ui.FrontierTheme
import com.courieriot.frontier.ui.GameScreen

class MainActivity : ComponentActivity() {
    private lateinit var vm: GameVM

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        vm = ViewModelProvider(this)[GameVM::class.java]
        setContent {
            FrontierTheme {
                GameScreen(vm)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        vm.onResume()
    }

    override fun onStop() {
        vm.onPause()
        super.onStop()
    }
}
