package com.ba2plus

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import com.ba2plus.state.CalculatorState
import com.ba2plus.state.PersistenceManager
import com.ba2plus.ui.CalcColors
import com.ba2plus.ui.CalculatorScreen

class MainActivity : ComponentActivity() {
    private lateinit var calcState: CalculatorState
    private lateinit var persistence: PersistenceManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        calcState = CalculatorState()
        persistence = PersistenceManager(this)
        persistence.restore(calcState)

        setContent {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CalcColors.bodyBackground)
                    .systemBarsPadding()
            ) {
                CalculatorScreen(calcState)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        if (::persistence.isInitialized) {
            persistence.save(calcState)
        }
    }
}
