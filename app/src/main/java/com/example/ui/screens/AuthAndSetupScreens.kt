package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.BundledSubject
import com.example.ui.components.iconForSubject
import com.example.ui.components.studyDividerBorder
import com.example.ui.components.studyFilterChipColors
import com.example.ui.components.studyInputFieldColors
import com.example.ui.components.studySecondaryOutlinedButtonColors
import com.example.ui.theme.studyColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    bundledSubjectsForClass: (Int) -> List<BundledSubject>,
    isBusy: Boolean,
    onCompleteSetup: (classLevel: Int, selectedBundled: List<BundledSubject>, customNames: List<String>) -> Unit
) {
    var selectedClass by remember { mutableIntStateOf(9) }
    val availableSubjects = remember(selectedClass) { bundledSubjectsForClass(selectedClass) }
    val selectedIds = remember(selectedClass) {
        mutableStateListOf<String>().apply {
            addAll(availableSubjects.take(4).map { it.subjectId })
        }
    }
    val customNames = remember { mutableStateListOf<String>() }
    var customInput by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .safeDrawingPadding()
                .padding(horizontal = 20.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 600.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.setup_title),
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            "CBSE Syllabus · Class 9 & 10",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Text(
                    stringResource(R.string.setup_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Text("1. Choose your class", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    listOf(9, 10).forEach { cls ->
                        val selected = selectedClass == cls
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .testTag("setup_class_$cls")
                                .clickable { selectedClass = cls },
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.studyColors.selectedNavTab
                                else MaterialTheme.colorScheme.surface
                            ),
                            border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                            else studyDividerBorder()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = "Class $cls",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Standard ${if (cls == 9) "IX" else "X"}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                val totalSelected = selectedIds.size + customNames.size
                Text(
                    text = "2. Choose your subjects ($totalSelected selected)",
                    style = MaterialTheme.typography.titleMedium
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    availableSubjects.forEach { subject ->
                        val isSelected = subject.subjectId in selectedIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) selectedIds.remove(subject.subjectId)
                                else selectedIds.add(subject.subjectId)
                                validationError = null
                            },
                            colors = studyFilterChipColors(),
                            label = { Text(subject.subjectName) },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isSelected) Icons.Default.Check else iconForSubject(subject.subjectId, subject.subjectName),
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.testTag("setup_subject_${subject.subjectId}")
                        )
                    }
                    customNames.forEach { name ->
                        FilterChip(
                            selected = true,
                            onClick = { customNames.remove(name) },
                            colors = studyFilterChipColors(),
                            label = { Text("$name (Custom)") },
                            leadingIcon = {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customInput,
                        onValueChange = {
                            customInput = it
                            validationError = null
                        },
                        label = { Text("Add another subject (optional)") },
                        singleLine = true,
                        colors = studyInputFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("setup_custom_subject_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val trimmed = customInput.trim()
                            val duplicate = availableSubjects.any { it.subjectName.equals(trimmed, true) } ||
                                customNames.any { it.equals(trimmed, true) }
                            when {
                                trimmed.isEmpty() -> validationError = "Enter a subject name to add."
                                duplicate -> validationError = "\"$trimmed\" is already in your list."
                                else -> {
                                    customNames.add(trimmed)
                                    customInput = ""
                                }
                            }
                        },
                        colors = studySecondaryOutlinedButtonColors(),
                        border = studyDividerBorder(),
                        modifier = Modifier.height(54.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "Add custom subject")
                    }
                }

                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }

                Button(
                    onClick = {
                        val chosenBundled = availableSubjects.filter { it.subjectId in selectedIds }
                        if (chosenBundled.isEmpty() && customNames.isEmpty()) {
                            validationError = "Please select at least one subject."
                        } else {
                            onCompleteSetup(selectedClass, chosenBundled, customNames.toList())
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("setup_complete_button"),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text("Start Studying", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }
    }
}
