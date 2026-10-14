package com.naryzach.ironlog.ui.exercises

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.naryzach.ironlog.data.db.ExerciseEntity
import com.naryzach.ironlog.data.displayName
import com.naryzach.ironlog.data.equipmentLabel

/** Screen title for an exercise: the movement, with its equipment on the line underneath. */
@Composable
fun ExerciseTitleBlock(exercise: ExerciseEntity) {
    Column {
        Text(exercise.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(exercise.equipmentLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
