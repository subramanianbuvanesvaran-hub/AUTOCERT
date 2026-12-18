package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AutomationProject
import com.example.data.model.ParticipantRecord
import com.example.data.model.TemplateSourceType
import com.example.data.model.TextMappingField
import com.example.engine.CertificatePdfEngine
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalAutoCertColors
import com.example.ui.theme.PoppinsFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@Composable
fun CertificateCanvas(
    automation: AutomationProject,
    participant: ParticipantRecord?,
    mappings: List<TextMappingField>,
    selectedMappingId: String? = null,
    interactive: Boolean = false,
    onSelectMapping: (String) -> Unit = {},
    onDragMapping: (String, Double, Double) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val colors = LocalAutoCertColors.current
    var bgBitmap by remember(automation.templateSourceType, automation.templateUriOrKey) {
        mutableStateOf<Bitmap?>(null)
    }

    LaunchedEffect(automation.templateSourceType, automation.templateUriOrKey) {
        bgBitmap = withContext(Dispatchers.IO) {
            CertificatePdfEngine.loadTemplateBitmap(
                context = context,
                sourceType = automation.templateSourceEnum(),
                uriOrKey = automation.templateUriOrKey,
                targetWidth = 1052,
                targetHeight = 744
            )
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(842f / 595f),
        shape = RoundedCornerShape(14.dp),
        color = colors.elevatedCharcoal,
        border = BorderStroke(1.dp, colors.subtleBorder)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(14.dp))
        ) {
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val scaleFactor = (widthPx / 842f).coerceIn(0.32f, 1.3f)

            val loaded = bgBitmap
            if (loaded != null) {
                Image(
                    bitmap = loaded.asImageBitmap(),
                    contentDescription = "Certificate template canvas",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
            } else {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(Color(0xFFF8FAFC))
                    drawRect(
                        color = Color(0xFF111315),
                        topLeft = Offset(14f, 14f),
                        size = size.copy(width = size.width - 28f, height = size.height - 28f),
                        style = Stroke(width = 4f)
                    )
                }
            }

            mappings.forEach { field ->
                val resolved = CertificatePdfEngine.resolveVariables(field.placeholder, automation, participant)
                val isSelected = interactive && field.id == selectedMappingId
                val centerX = (field.xPercent.toFloat().coerceIn(0.05f, 0.95f)) * widthPx
                val centerY = (field.yPercent.toFloat().coerceIn(0.08f, 0.94f)) * heightPx

                val fontFamily = when (field.fontFamily.lowercase()) {
                    "poppins" -> PoppinsFontFamily
                    "serif" -> FontFamily.Serif
                    "monospace" -> FontFamily.Monospace
                    else -> InterFontFamily
                }
                val parsedColor = remember(field.colorHex) {
                    runCatching { Color(android.graphics.Color.parseColor(field.colorHex)) }
                        .getOrDefault(Color(0xFF111315))
                }
                val textAlign = when (field.alignment.uppercase()) {
                    "LEFT" -> TextAlign.Start
                    "RIGHT" -> TextAlign.End
                    else -> TextAlign.Center
                }

                Box(
                    modifier = Modifier
                        .offset {
                            IntOffset(
                                x = (centerX - (widthPx * 0.36f)).roundToInt(),
                                y = (centerY - 18f).roundToInt()
                            )
                        }
                        .fillMaxWidth(0.72f)
                        .then(
                            if (interactive) {
                                Modifier
                                    .border(
                                        width = if (isSelected) 1.5.dp else 0.75.dp,
                                        color = if (isSelected) colors.auroraGreen else colors.subtleBorder.copy(alpha = 0.45f),
                                        shape = RoundedCornerShape(6.dp)
                                    )
                                    .background(
                                        if (isSelected) colors.auroraGreen.copy(alpha = 0.10f) else Color.Transparent,
                                        RoundedCornerShape(6.dp)
                                    )
                                    .clickable { onSelectMapping(field.id) }
                                    .pointerInput(field.id, widthPx, heightPx) {
                                        detectDragGestures(
                                            onDragStart = { onSelectMapping(field.id) },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                val newX = (field.xPercent + dragAmount.x / widthPx).coerceIn(0.08, 0.92)
                                                val newY = (field.yPercent + dragAmount.y / heightPx).coerceIn(0.08, 0.92)
                                                onDragMapping(field.id, newX, newY)
                                            }
                                        )
                                    }
                                    .padding(horizontal = 6.dp, vertical = 3.dp)
                            } else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = resolved,
                        color = parsedColor,
                        fontFamily = fontFamily,
                        fontSize = (field.fontSizeSp * scaleFactor).sp,
                        fontWeight = if (field.bold) FontWeight.Bold else FontWeight.Normal,
                        fontStyle = if (field.italic) FontStyle.Italic else FontStyle.Normal,
                        letterSpacing = (field.letterSpacing * scaleFactor).sp,
                        textAlign = textAlign,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}
