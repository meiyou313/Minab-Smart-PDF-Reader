package com.minab.smartpdf.pdf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.minab.smartpdf.R
import kotlin.math.max
import kotlin.math.min

@Composable
fun RegionSnipOverlay(
    onConfirmRegion: (leftRatio: Float, topRatio: Float, rightRatio: Float, bottomRatio: Float) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    var startOffset by remember { mutableStateOf<Offset?>(null) }
    var endOffset by remember { mutableStateOf<Offset?>(null) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { boxSize = it }
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        startOffset = offset
                        endOffset = offset
                    },
                    onDrag = { change, _ ->
                        change.consume()
                        endOffset = change.position
                    }
                )
            }
    ) {
        val s = startOffset ?: Offset(boxSize.width * 0.15f, boxSize.height * 0.25f)
        val e = endOffset ?: Offset(boxSize.width * 0.85f, boxSize.height * 0.55f)
        val left = min(s.x, e.x).coerceIn(0f, boxSize.width.toFloat())
        val top = min(s.y, e.y).coerceIn(0f, boxSize.height.toFloat())
        val right = max(s.x, e.x).coerceIn(0f, boxSize.width.toFloat())
        val bottom = max(s.y, e.y).coerceIn(0f, boxSize.height.toFloat())

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Color.Black.copy(alpha = 0.45f))
            drawRect(
                color = Color.Transparent,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                blendMode = BlendMode.Clear
            )
            drawRect(
                color = Color(0xFF4F46E5),
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(width = 4f)
            )
        }

        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 48.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = stringResource(R.string.snip_drag_hint),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
            )
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 32.dp)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(28.dp))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FilledTonalButton(onClick = onCancel) {
                Icon(Icons.Default.Close, contentDescription = null)
                Text(stringResource(R.string.cancel), modifier = Modifier.padding(start = 6.dp))
            }
            FilledTonalButton(
                onClick = {
                    val w = boxSize.width.coerceAtLeast(1).toFloat()
                    val h = boxSize.height.coerceAtLeast(1).toFloat()
                    onConfirmRegion(left / w, top / h, right / w, bottom / h)
                }
            ) {
                Icon(Icons.Default.Check, contentDescription = null)
                Text(stringResource(R.string.ask_ai_about_region), modifier = Modifier.padding(start = 6.dp))
            }
        }
    }
}
