package com.grievtech.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.grievtech.app.R
import com.grievtech.app.data.model.*
import com.grievtech.app.ui.components.*
import com.grievtech.app.util.Resource
import com.grievtech.app.util.labelResource

@Composable
fun TrackComplaintScreen(trackingId: String, onBackClick: () -> Unit,
    modifier: Modifier = Modifier, byInternalId: Boolean = false,
    viewModel: ComplaintReadViewModel = hiltViewModel()) {
    val state by viewModel.track.collectAsState()
    LaunchedEffect(trackingId, byInternalId) { viewModel.track(trackingId, byInternalId) }
    Scaffold(modifier = modifier, topBar = { GrievTopBar(title = stringResource(R.string.p5_track), onBackClick = onBackClick,
        actions = { TextButton(onClick = { viewModel.track(trackingId, byInternalId) }) { Text(stringResource(R.string.p5_refresh)) } }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            when (val result = state) {
                Resource.Loading -> CircularProgressIndicator()
                is Resource.Error -> Text(stringResource(if (result.message == "NOT_FOUND") R.string.p5_not_found else R.string.p5_error))
                is Resource.Success -> TrackContent(result.data)
            }
        }
    }
}

@Composable
private fun TrackContent(result: TrackResult) {
    val context = LocalContext.current
    Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(result.trackingId, style = MaterialTheme.typography.labelLarge)
            Text(result.title, style = MaterialTheme.typography.headlineSmall)
            Text(result.category.labelResource())
            StatusChip(result.status); PriorityBadge(result.priority)
            result.description?.let { Text(it) }
            result.address?.let { Text(it) }
            result.submittedBy?.let { Text(stringResource(R.string.p5_by, it)) }
            Text(stringResource(R.string.p5_created, result.createdAt.take(10)))
            result.resolvedAt?.let { Text(stringResource(R.string.p5_resolved, it.take(10))) }
            if (result.grouped || result.reportCount > 1) Text(stringResource(R.string.p6_grouped, result.reportCount))
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.p5_timeline), style = MaterialTheme.typography.titleLarge)
            ComplaintStatus.entries.forEach { step ->
                val events = result.history.filter { it.status == step }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(if (events.isNotEmpty()) "●" else "○", color = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(step.labelResource(), style = MaterialTheme.typography.titleMedium)
                        if (events.isEmpty()) Text(stringResource(if (step == result.status) R.string.p5_current else R.string.p5_no_event))
                        events.forEach { event ->
                            event.at?.let { Text(it.replace('T', ' ').take(16)) }
                            event.note?.let { Text(it) }
                        }
                    }
                }
            }
        }
    }
    result.mediaUrl?.takeIf { it.startsWith("https://") }?.let { url ->
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(stringResource(R.string.p5_evidence), style = MaterialTheme.typography.titleMedium)
                if (result.mediaType == MediaType.IMAGE) AsyncImage(model = url, contentDescription = stringResource(R.string.p5_evidence), modifier = Modifier.fillMaxWidth().height(220.dp))
                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) { Text(stringResource(R.string.p5_open)) }
            }
        }
    }
}
