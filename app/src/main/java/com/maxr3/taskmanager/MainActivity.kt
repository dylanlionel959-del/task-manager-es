package com.maxr3.taskmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.maxr3.taskmanager.ui.TaskManagerRoot
import com.maxr3.taskmanager.ui.TaskViewModel

class MainActivity : ComponentActivity() {

  private val viewModel: TaskViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      TaskManagerRoot(viewModel = viewModel)
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshNow()
  }
}
