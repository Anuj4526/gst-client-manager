package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pattern
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SkyBluePrimary
import com.example.ui.theme.TealSuccess
import kotlin.math.hypot

/**
 * Interactive 3x3 touch-drag Pattern Lock grid.
 * Calls [onPatternCompleted] with a dash-delimited dot sequence (e.g. "0-1-2-5-8") on finger release.
 */
@Composable
fun PatternLockPad(
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    isSuccess: Boolean = false,
    onPatternStart: () -> Unit = {},
    onPatternCompleted: (String) -> Unit
) {
    var selectedDots by remember { mutableStateOf<List<Int>>(emptyList()) }
    var currentDragOffset by remember { mutableStateOf<Offset?>(null) }

    val activeColor = when {
        isError -> DangerRed
        isSuccess -> TealSuccess
        else -> SkyBluePrimary
    }
    val inactiveDotColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceRingColor = activeColor.copy(alpha = 0.22f)

    Box(
        modifier = modifier
            .sizeIn(maxWidth = 270.dp, maxHeight = 270.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("pattern_lock_pad"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .pointerInput(Unit) {
                    fun dotCenters(w: Float, h: Float): List<Offset> {
                        val stepX = w / 3f
                        val stepY = h / 3f
                        return List(9) { idx ->
                            val row = idx / 3
                            val col = idx % 3
                            Offset(stepX * col + stepX / 2f, stepY * row + stepY / 2f)
                        }
                    }

                    fun findTouchedDot(pos: Offset, centers: List<Offset>, hitRadius: Float): Int? {
                        centers.forEachIndexed { index, center ->
                            if (hypot(pos.x - center.x, pos.y - center.y) <= hitRadius) {
                                return index
                            }
                        }
                        return null
                    }

                    detectDragGestures(
                        onDragStart = { startOffset ->
                            onPatternStart()
                            val centers = dotCenters(size.width.toFloat(), size.height.toFloat())
                            val hitRadius = (size.width / 3f) * 0.36f
                            val hit = findTouchedDot(startOffset, centers, hitRadius)
                            selectedDots = if (hit != null) listOf(hit) else emptyList()
                            currentDragOffset = startOffset
                        },
                        onDrag = { change, _ ->
                            change.consume()
                            val pos = change.position
                            currentDragOffset = pos
                            val centers = dotCenters(size.width.toFloat(), size.height.toFloat())
                            val hitRadius = (size.width / 3f) * 0.36f
                            val hit = findTouchedDot(pos, centers, hitRadius)
                            if (hit != null && hit !in selectedDots) {
                                // Also connect skipped intermediate center dot if dragging straight across
                                val prev = selectedDots.lastOrNull()
                                val updated = selectedDots.toMutableList()
                                if (prev != null) {
                                    val mid = middleDot(prev, hit)
                                    if (mid != null && mid !in updated) {
                                        updated.add(mid)
                                    }
                                }
                                updated.add(hit)
                                selectedDots = updated
                            }
                        },
                        onDragEnd = {
                            currentDragOffset = null
                            if (selectedDots.isNotEmpty()) {
                                val pattern = selectedDots.joinToString("-")
                                selectedDots = emptyList()
                                onPatternCompleted(pattern)
                            }
                        },
                        onDragCancel = {
                            currentDragOffset = null
                            selectedDots = emptyList()
                        }
                    )
                }
        ) {
            val stepX = size.width / 3f
            val stepY = size.height / 3f
            val centers = List(9) { idx ->
                val row = idx / 3
                val col = idx % 3
                Offset(stepX * col + stepX / 2f, stepY * row + stepY / 2f)
            }

            // Draw connecting lines
            if (selectedDots.size >= 2) {
                for (i in 0 until selectedDots.size - 1) {
                    drawLine(
                        color = activeColor,
                        start = centers[selectedDots[i]],
                        end = centers[selectedDots[i + 1]],
                        strokeWidth = 10f,
                        cap = StrokeCap.Round
                    )
                }
            }
            val dragPos = currentDragOffset
            if (dragPos != null && selectedDots.isNotEmpty()) {
                drawLine(
                    color = activeColor.copy(alpha = 0.55f),
                    start = centers[selectedDots.last()],
                    end = dragPos,
                    strokeWidth = 8f,
                    cap = StrokeCap.Round
                )
            }

            // Draw 9 grid dots
            centers.forEachIndexed { idx, center ->
                val isSelected = idx in selectedDots
                if (isSelected) {
                    drawCircle(
                        color = surfaceRingColor,
                        radius = 36f,
                        center = center
                    )
                    drawCircle(
                        color = activeColor,
                        radius = 15f,
                        center = center
                    )
                } else {
                    drawCircle(
                        color = inactiveDotColor.copy(alpha = 0.45f),
                        radius = 14f,
                        center = center
                    )
                }
            }
        }
    }
}

private fun middleDot(a: Int, b: Int): Int? {
    val ar = a / 3
    val ac = a % 3
    val br = b / 3
    val bc = b % 3
    return if ((ar + br) % 2 == 0 && (ac + bc) % 2 == 0) {
        val mr = (ar + br) / 2
        val mc = (ac + bc) / 2
        mr * 3 + mc
    } else {
        null
    }
}

@Composable
fun PatternSetupDialog(
    title: String = "Set Pattern Lock",
    onConfirmPattern: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var firstPattern by remember { mutableStateOf<String?>(null) }
    var statusMessage by remember { mutableStateOf("Connect at least 4 dots to draw your pattern") }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Pattern,
                contentDescription = "Pattern Lock",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (firstPattern == null) title else "Confirm Pattern",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isError) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                PatternLockPad(
                    isError = isError,
                    onPatternStart = { isError = false },
                    onPatternCompleted = { drawn ->
                        val count = drawn.split("-").size
                        if (count < 4) {
                            isError = true
                            statusMessage = "Connect at least 4 dots. Please try again."
                        } else if (firstPattern == null) {
                            firstPattern = drawn
                            isError = false
                            statusMessage = "Draw the same pattern again to confirm"
                        } else if (firstPattern == drawn) {
                            onConfirmPattern(drawn)
                        } else {
                            isError = true
                            statusMessage = "Patterns didn't match. Draw again to confirm."
                        }
                    }
                )
            }
        },
        confirmButton = {
            if (firstPattern != null) {
                TextButton(
                    onClick = {
                        firstPattern = null
                        isError = false
                        statusMessage = "Connect at least 4 dots to draw your pattern"
                    }
                ) {
                    Text("Redraw")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun PatternVerificationDialog(
    title: String = "Verify Current Pattern",
    subtitle: String = "Draw your current pattern to continue",
    onVerify: (String, (Boolean) -> Unit) -> Unit,
    onSuccess: () -> Unit,
    onDismiss: () -> Unit
) {
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Filled.Pattern,
                contentDescription = "Verify Pattern",
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = errorText ?: subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (errorText != null) DangerRed else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                PatternLockPad(
                    isError = errorText != null,
                    onPatternStart = { errorText = null },
                    onPatternCompleted = { drawn ->
                        onVerify(drawn) { ok ->
                            if (ok) {
                                onSuccess()
                            } else {
                                errorText = "Incorrect pattern. Try again."
                            }
                        }
                    }
                )
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
