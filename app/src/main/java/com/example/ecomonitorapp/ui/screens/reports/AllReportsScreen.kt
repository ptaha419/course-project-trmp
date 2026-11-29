package com.example.ecomonitorapp.ui.screens.reports

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.ecomonitorapp.data.managers.SessionManager
import com.example.ecomonitorapp.data.repositories.ReportRepository

@Composable
fun AllReportsScreen(onOpenReport: (Long) -> Unit) {
    val context = LocalContext.current
    val repository = remember {
        ReportRepository(context = context, session = SessionManager(context))
    }
    ReportsListScreen(
        reportsFlow = repository.observeAll(),
        onOpenReport = onOpenReport,
    )
}