package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.SupabaseConfig
import com.example.data.SupabaseConnectionState
import com.example.data.SupabaseSchema
import com.example.ui.theme.LocalSevaColors
import com.example.ui.theme.MonoCodeSmall

@Composable
fun SupabaseSetupModal(
    config: SupabaseConfig,
    onSaveAndTest: (projectUrl: String, anonKey: String) -> Unit,
    onResetDemo: () -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var projectUrl by remember(config.projectUrl) { mutableStateOf(config.projectUrl) }
    var anonKey by remember(config.anonKey) { mutableStateOf(config.anonKey) }
    var showKey by remember { mutableStateOf(false) }
    var copiedSql by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current
    val seva = LocalSevaColors.current

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        BackHandler(onBack = onDismiss)

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Surface(
                    color = seva.headerDeep,
                    contentColor = Color.White
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Supabase Backend Setup",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Connect credentials or copy full SQL schema",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.78f)
                                )
                            }
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("close_supabase_modal_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = Color.White
                            )
                        }
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.testTag("supabase_tab_credentials"),
                        text = { Text("API Keys & Sync") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.testTag("supabase_tab_sql"),
                        text = { Text("Complete SQL Schema") }
                    )
                }

                if (selectedTab == 0) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Status Banner
                        val (bannerBg, bannerFg, icon) = when (config.connectionState) {
                            SupabaseConnectionState.CONNECTED -> Triple(
                                seva.successContainer,
                                seva.onSuccessContainer,
                                Icons.Rounded.CloudDone
                            )
                            SupabaseConnectionState.ERROR -> Triple(
                                seva.dangerContainer,
                                seva.onDangerContainer,
                                Icons.Rounded.CloudOff
                            )
                            else -> Triple(
                                seva.warningContainer,
                                seva.onWarningContainer,
                                Icons.Rounded.Storage
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = bannerBg,
                            border = BorderStroke(1.dp, bannerFg.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = bannerFg
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = when (config.connectionState) {
                                            SupabaseConnectionState.CONNECTED -> "Connected to Supabase"
                                            SupabaseConnectionState.TESTING -> "Testing Connection..."
                                            SupabaseConnectionState.ERROR -> "Connection Issue (Fallback Active)"
                                            SupabaseConnectionState.DEMO_FALLBACK -> "Realistic Demo / Fallback Data Active"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = bannerFg
                                    )
                                    Text(
                                        text = config.statusMessage,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = bannerFg.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = projectUrl,
                            onValueChange = { projectUrl = it },
                            label = { Text("Supabase Project URL") },
                            placeholder = { Text("https://your-project-id.supabase.co") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_url_input")
                        )

                        OutlinedTextField(
                            value = anonKey,
                            onValueChange = { anonKey = it },
                            label = { Text("Supabase Anon Key") },
                            placeholder = { Text("eyJhbGciOiJIUzI1NiIsInR5cCI6...") },
                            singleLine = true,
                            visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showKey = !showKey }) {
                                    Icon(
                                        imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle key visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_anon_key_input")
                        )

                        Text(
                            text = "Credentials are stored locally on this device using Jetpack DataStore. Only HTTPS public Supabase URLs are accepted.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Button(
                            onClick = { onSaveAndTest(projectUrl, anonKey) },
                            enabled = config.connectionState != SupabaseConnectionState.TESTING,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("save_test_supabase_button")
                        ) {
                            if (config.connectionState == SupabaseConnectionState.TESTING) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Testing Supabase Connection...")
                            } else {
                                Text("Save & Test Connection")
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                projectUrl = ""
                                anonKey = ""
                                onResetDemo()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("reset_demo_data_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear Keys & Restore Demo Data")
                        }
                    }
                } else {
                    // Complete SQL Schema Tab
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tables, Triggers & Storage Buckets",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "Paste into Supabase Dashboard -> SQL Editor",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(SupabaseSchema.COMPLETE_SQL_SCHEMA))
                                    copiedSql = true
                                },
                                modifier = Modifier.testTag("copy_sql_schema_button")
                            ) {
                                Icon(
                                    imageVector = if (copiedSql) Icons.Rounded.CheckCircle else Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_sql),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (copiedSql) "Copied!" else "Copy SQL")
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFF0F1629),
                            border = BorderStroke(1.dp, Color(0xFF283559))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                                    .padding(14.dp)
                            ) {
                                Text(
                                    text = SupabaseSchema.COMPLETE_SQL_SCHEMA,
                                    style = MonoCodeSmall,
                                    color = Color(0xFFE2E8F8),
                                    fontWeight = FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
