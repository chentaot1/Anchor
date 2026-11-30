package com.anchor.adhd.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.anchor.adhd.data.AnchorContainer
import com.anchor.adhd.data.prefs.UserPreferences
import com.anchor.adhd.ui.components.HarborCtaButton
import com.anchor.adhd.ui.copy.AppCopy
import kotlinx.coroutines.launch

@Composable
fun ModelOnboarding(container: AnchorContainer, content: @Composable () -> Unit) {
    val complete by container.preferences.modelOnboardingComplete.collectAsState(initial = null)
    when (complete) {
        null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        true -> content()
        false -> {
            val syllabusEnabled by container.preferences.syllabusEnabled.collectAsState(
                initial = UserPreferences.DEFAULT_SYLLABUS_ENABLED,
            )
            var syllabusChoice by rememberSaveable { mutableStateOf<Boolean?>(null) }
            var finishing by remember { mutableStateOf(false) }
            val scope = rememberCoroutineScope()
            val continueToApp: () -> Unit = {
                if (!finishing) {
                    finishing = true
                    scope.launch {
                        try { container.preferences.completeModelOnboarding(syllabusChoice) }
                        finally { finishing = false }
                    }
                }
            }
            BackHandler(onBack = continueToApp)
            ModelOnboardingScreen(
                syllabusEnabled = syllabusChoice ?: syllabusEnabled,
                onSyllabusEnabledChange = { syllabusChoice = it },
                finishing = finishing,
                onContinue = continueToApp,
            )
        }
    }
}

@Composable
fun ModelOnboardingScreen(
    syllabusEnabled: Boolean,
    onSyllabusEnabledChange: (Boolean) -> Unit,
    finishing: Boolean = false,
    onContinue: () -> Unit,
) {
    Surface(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.Center) {
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Welcome to Anchor", style = MaterialTheme.typography.headlineMedium)
                    Text("Pick one thing to do next, then start a focus session.", style = MaterialTheme.typography.bodyLarge)
                }
                Row(
                    modifier = Modifier.fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .toggleable(
                            value = syllabusEnabled,
                            enabled = !finishing,
                            role = Role.Switch,
                            onValueChange = onSyllabusEnabledChange,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(AppCopy.STUDENT_MODE, style = MaterialTheme.typography.titleMedium)
                        Text(
                            AppCopy.STUDENT_MODE_DESCRIPTION,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = syllabusEnabled, onCheckedChange = null, enabled = !finishing)
                }
                HarborCtaButton(
                    onClick = onContinue,
                    enabled = !finishing,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                    Text(if (finishing) "Opening Anchor…" else "Get started")
                }
            }
        }
    }
}
