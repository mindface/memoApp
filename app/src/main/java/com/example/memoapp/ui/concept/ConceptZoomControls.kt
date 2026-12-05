package com.example.memoapp.ui.concept

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

@Composable
fun ConceptZoomControls(
    currentScale: Float,
    onZoomIn: () -> Unit,
    onZoomOut: () -> Unit,
    onResetZoom: () -> Unit,
    onSmartZoom: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.padding(16.dp),
        shadowElevation = 4.dp,
        color = Color.White,
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // Zoom In (+)
            IconButton(
                onClick = onZoomIn,
                modifier = Modifier.size(40.dp)
            ) {
                Text(text = "＋", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = Color.Black)
            }

            // Percentage / Reset (100%)
            TextButton(
                onClick = onResetZoom,
                contentPadding = PaddingValues(2.dp),
                modifier = Modifier.height(32.dp)
            ) {
                val pct = (currentScale * 100).roundToInt()
                Text(text = "${pct}%", fontSize = 12.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = Color(0xFF4285F4))
            }

            // Zoom Out (-)
            IconButton(
                onClick = onZoomOut,
                modifier = Modifier.size(40.dp)
            ) {
                Text(text = "ー", fontSize = 18.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = Color.Black)
            }

            Box(
                modifier = Modifier
                    .width(32.dp)
                    .height(1.dp)
                    .background(Color.LightGray)
            )

            // Smart Zoom (Fit All / Focus)
            IconButton(
                onClick = onSmartZoom,
                modifier = Modifier.size(40.dp)
            ) {
                Text(text = "🎯", fontSize = 16.sp)
            }
        }
    }
}
