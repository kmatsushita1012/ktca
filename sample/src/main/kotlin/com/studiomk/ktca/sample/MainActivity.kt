package com.studiomk.ktca.sample

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.studiomk.ktca.sample.ui.theme.KtcaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            KtcaTheme {
//                HomeScreen(store)
            }
        }
//        val store = Store(Counter.State(), Counter) { message ->
//            Log.d("Main Store", message) // or use custom logger
//        }
//        setContent {
//            KtcaTheme {
//                CounterScreen(store)
//            }
//        }
    }
}

