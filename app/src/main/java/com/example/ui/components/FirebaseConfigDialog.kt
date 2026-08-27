package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanBorder
import com.example.ui.theme.SomadhanCardBg
import com.example.ui.theme.SomadhanError
import com.example.ui.theme.SomadhanInfo
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanSuccess
import com.example.ui.theme.SomadhanTextHint
import com.example.ui.theme.SomadhanTextPrimary
import com.example.ui.theme.SomadhanTextSecondary
import com.example.ui.viewmodel.SomadhanViewModel
import com.example.util.FirebaseConfigHelper
import kotlinx.coroutines.launch

@Composable
fun FirebaseConfigDialog(
    viewModel: SomadhanViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    var projectId by remember { mutableStateOf(FirebaseConfigHelper.getSavedProjectId(context)) }
    var apiKey by remember { mutableStateOf(FirebaseConfigHelper.getSavedApiKey(context)) }
    var appId by remember { mutableStateOf(FirebaseConfigHelper.getSavedAppId(context)) }
    var storageBucket by remember { mutableStateOf(FirebaseConfigHelper.getSavedStorageBucket(context)) }

    var jsonPasteInput by remember { mutableStateOf("") }
    var showJsonPasteBox by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var isTestSuccess by remember { mutableStateOf<Boolean?>(null) }
    var isTesting by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(SomadhanOrange.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudSync,
                                contentDescription = null,
                                tint = SomadhanOrange,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Firebase ক্লাউড প্রজেক্ট কনফিগ",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = SomadhanTextPrimary
                            )
                            Text(
                                text = "আপনার নিজস্ব Firebase ডেটাবেস সংযোগ করুন",
                                fontSize = 11.sp,
                                color = SomadhanTextSecondary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = SomadhanTextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = SomadhanBorder)
                Spacer(modifier = Modifier.height(14.dp))

                // Info Box
                Surface(
                    color = SomadhanInfo.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = SomadhanInfo,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "আপনার Firebase Console-এর Project ID এবং Web API Key প্রদান করে সেভ করলেই সরাসরি রিয়েল-টাইমে সকল ইউজার ও ডাটা লোড হবে।",
                            fontSize = 11.5.sp,
                            color = SomadhanTextSecondary,
                            lineHeight = 16.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Quick JSON Paste Toggle Button
                OutlinedButton(
                    onClick = { showJsonPasteBox = !showJsonPasteBox },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = SomadhanOrange)
                ) {
                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        if (showJsonPasteBox) "গুগল-সার্ভিস JSON বক্স লুকান" else "google-services.json পেস্ট করে অটো-ফিল করুন",
                        fontSize = 12.sp
                    )
                }

                if (showJsonPasteBox) {
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = jsonPasteInput,
                        onValueChange = { input ->
                            jsonPasteInput = input
                            val parsed = FirebaseConfigHelper.parseGoogleServicesJson(input)
                            if (parsed != null) {
                                projectId = parsed.projectId
                                apiKey = parsed.apiKey
                                appId = parsed.appId
                                storageBucket = parsed.storageBucket
                                Toast.makeText(context, "JSON থেকে প্রজেক্ট তথ্য সফলভাবে পূরণ হয়েছে!", Toast.LENGTH_SHORT).show()
                            }
                        },
                        label = { Text("google-services.json ফাইল কনটেন্ট পেস্ট করুন", fontSize = 11.sp) },
                        placeholder = { Text("{\n  \"project_info\": { \"project_id\": \"...\" }\n}", fontSize = 11.sp) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp, max = 140.dp),
                        textStyle = androidx.compose.ui.text.TextStyle(fontSize = 11.sp, color = SomadhanTextPrimary),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = SomadhanOrange,
                            unfocusedBorderColor = SomadhanBorder
                        )
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // 1. Project ID
                Text("Firebase Project ID *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = projectId,
                    onValueChange = { projectId = it },
                    placeholder = { Text("যেমন: somadhan-app বা my-firebase-id", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("firebase_config_project_id_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SomadhanOrange,
                        unfocusedBorderColor = SomadhanBorder,
                        focusedTextColor = SomadhanTextPrimary,
                        unfocusedTextColor = SomadhanTextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 2. API Key
                Text("Web API Key / Android API Key *", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    placeholder = { Text("AIzaSy...", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("firebase_config_api_key_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SomadhanOrange,
                        unfocusedBorderColor = SomadhanBorder,
                        focusedTextColor = SomadhanTextPrimary,
                        unfocusedTextColor = SomadhanTextPrimary
                    )
                )

                Spacer(modifier = Modifier.height(10.dp))

                // 3. Storage Bucket
                Text("Storage Bucket (ঐচ্ছিক)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = SomadhanTextPrimary)
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = storageBucket,
                    onValueChange = { storageBucket = it },
                    placeholder = { Text("$projectId.appspot.com", fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = SomadhanOrange,
                        unfocusedBorderColor = SomadhanBorder,
                        focusedTextColor = SomadhanTextPrimary,
                        unfocusedTextColor = SomadhanTextPrimary
                    )
                )

                // Test Connection Status Display
                if (testResultText != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        color = if (isTestSuccess == true) SomadhanSuccess.copy(alpha = 0.12f) else SomadhanError.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                1.dp,
                                if (isTestSuccess == true) SomadhanSuccess.copy(alpha = 0.4f) else SomadhanError.copy(alpha = 0.4f),
                                RoundedCornerShape(8.dp)
                            )
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = if (isTestSuccess == true) Icons.Default.CheckCircle else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (isTestSuccess == true) SomadhanSuccess else SomadhanError,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = testResultText ?: "",
                                fontSize = 11.5.sp,
                                color = if (isTestSuccess == true) SomadhanSuccess else SomadhanError,
                                lineHeight = 16.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (projectId.isBlank()) {
                        Toast.makeText(context, "অনুগ্রহ করে Project ID দিন", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    isSaving = true
                    viewModel.reconfigureFirebaseAndSync(
                        context = context,
                        projectId = projectId.trim(),
                        apiKey = apiKey.trim(),
                        appId = appId.trim(),
                        bucket = storageBucket.trim()
                    ) { success, msg ->
                        isSaving = false
                        isTestSuccess = success
                        testResultText = msg
                    }
                },
                enabled = !isSaving && !isTesting,
                colors = ButtonDefaults.buttonColors(containerColor = SomadhanOrange),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.testTag("firebase_config_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সিঙ্ক হচ্ছে...", fontSize = 12.sp, color = Color.White)
                } else {
                    Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("সংরক্ষণ ও লাইভ সিঙ্ক", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    isTesting = true
                    coroutineScope.launch {
                        val res = FirebaseConfigHelper.testConnection(context)
                        isTesting = false
                        isTestSuccess = res.first
                        testResultText = res.second
                    }
                },
                enabled = !isSaving && !isTesting,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = SomadhanInfo)
            ) {
                if (isTesting) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), color = SomadhanInfo, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("কানেকশন টেস্ট", fontSize = 11.5.sp)
                }
            }
        },
        containerColor = SomadhanCardBg,
        shape = RoundedCornerShape(16.dp)
    )
}
