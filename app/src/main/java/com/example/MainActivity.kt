package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.db.AppDatabase
import com.example.data.repository.DiscountRepository
import com.example.ui.DiscountViewModel
import com.example.ui.DiscountViewModelFactory
import com.example.ui.main.MainScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    // Initialize Room Database, DAO & Repository
    val database = AppDatabase.getDatabase(applicationContext)
    val dao = database.transactionDao()
    val repository = DiscountRepository(dao)

    // Instantiate State ViewModel
    val viewModel: DiscountViewModel by viewModels {
      DiscountViewModelFactory(application, repository)
    }

    setContent {
      MyApplicationTheme {
        MainScreen(viewModel = viewModel)
      }
    }
  }
}
