package com.example.presentation.compatibility

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.domain.model.ClothingItem
import com.example.presentation.common.WearWiseCard
import com.example.presentation.common.WearWiseTopBar
import com.example.ui.theme.CardBorder
import com.example.ui.theme.CardElevated
import com.example.ui.theme.CoutureAmber
import com.example.ui.theme.CoutureEmerald
import com.example.ui.theme.CoutureRose
import com.example.ui.theme.DarkNavyBg
import com.example.ui.theme.RoyalElectricViolet
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun OutfitCompatibilityScreen(
    viewModel: OutfitCompatibilityViewModel,
    onNavigateBack: () -> Unit,
    onSendToTryOn: () -> Unit
) {
    val context = LocalContext.current
    val wardrobe by viewModel.wardrobeItems.collectAsState()
    val selectedItems by viewModel.selectedItems.collectAsState()
    val result by viewModel.compatibilityResult.collectAsState()
    val selectedOccasion by viewModel.selectedOccasion.collectAsState()

    var showWardrobePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkNavyBg)
            .testTag("outfit_compatibility_screen")
    ) {
        WearWiseTopBar(
            title = "AI OUTFIT",
            subtitle = "COMPATIBILITY SCORE",
            userAvatarRes = com.example.presentation.common.WearWiseDrawables.UserAvatar,
            onAvatarClick = onNavigateBack,
            showNotification = false
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header / Occasion Selector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Select Outfit Pieces", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Pick items from your digital wardrobe to analyze match", color = TextSecondary, fontSize = 12.sp)
                }
                Button(
                    onClick = { showWardrobePicker = true },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricViolet)
                ) {
                    Icon(Icons.Default.Add, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Item", fontSize = 12.sp)
                }
            }

            // Selected Items Tray
            if (selectedItems.isEmpty()) {
                WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.AutoAwesome, null, tint = CoutureAmber, modifier = Modifier.size(36.dp))
                        Spacer(Modifier.height(8.dp))
                        Text("No items selected yet", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Tap 'Add Item' to select tops, bottoms, shoes, and accessories.", color = TextSecondary, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 4.dp)
                ) {
                    items(selectedItems, key = { it.id }) { item ->
                        Box(
                            modifier = Modifier
                                .width(90.dp)
                                .height(120.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(CardElevated)
                                .border(1.dp, CardBorder, RoundedCornerShape(8.dp))
                        ) {
                            val img = item.imageUri ?: item.imageUrl ?: item.imageRes
                            if (img != null) {
                                AsyncImage(img, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            }
                            IconButton(
                                onClick = { viewModel.removeItem(item) },
                                modifier = Modifier.align(Alignment.TopEnd).size(24.dp).background(Color(0xCC101421), CircleShape)
                            ) {
                                Icon(Icons.Default.Close, "Remove", tint = Color.White, modifier = Modifier.size(14.sp.value.dp))
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomCenter)
                                    .background(Color(0xCC101421))
                                    .padding(4.dp)
                            ) {
                                Text(item.name, color = TextPrimary, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // Occasion Filter Chips
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Everyday", "Work", "Formal", "Party", "Sport", "Travel").forEach { occ ->
                    val selected = selectedOccasion == occ
                    Surface(
                        modifier = Modifier.clip(RoundedCornerShape(16.dp)).clickable { viewModel.setOccasion(occ) },
                        color = if (selected) RoyalElectricViolet else CardElevated,
                        border = androidx.compose.foundation.BorderStroke(1.dp, if (selected) RoyalElectricViolet else CardBorder)
                    ) {
                        Text(occ, color = if (selected) Color.White else TextSecondary, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp))
                    }
                }
            }

            // Compatibility Score Dashboard
            if (selectedItems.isNotEmpty()) {
                WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("COMPATIBILITY SCORE", color = CoutureAmber, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                        Spacer(Modifier.height(14.dp))

                        Box(
                            modifier = Modifier.size(130.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(
                                progress = { result.overallScore / 100f },
                                modifier = Modifier.fillMaxSize(),
                                color = RoyalElectricViolet,
                                strokeWidth = 10.dp,
                                trackColor = CardElevated
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${result.overallScore}%", color = TextPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp)
                                Text(result.matchLevel, color = CoutureEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(Modifier.height(16.dp))
                        Text(result.detailedExplanation, color = TextSecondary, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                    }
                }

                // AI Style Check & Results Section
                WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.AutoAwesome, null, tint = CoutureAmber, modifier = Modifier.size(18.dp))
                            Text("AI Style Check & Results", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        }

                        CalibrationRow("Detected Outfit Style", result.detectedStyle)
                        CalibrationRow("Style Compatibility", "${result.styleCompatibilityScore}%")

                        Spacer(Modifier.height(4.dp))
                        Text("Category Breakdown", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        result.categories.forEach { cat ->
                            Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("${cat.name} (${cat.weight}%)", color = TextSecondary, fontSize = 11.sp)
                                    Text("${cat.score}%", color = TextPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { cat.score / 100f },
                                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                                    color = RoyalElectricViolet,
                                    trackColor = CardElevated
                                )
                            }
                        }

                        if (result.strengths.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Strengths", color = CoutureEmerald, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            result.strengths.forEach { s ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.CheckCircle, null, tint = CoutureEmerald, modifier = Modifier.size(14.dp))
                                    Text(s, color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }

                        if (result.weaknesses.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Areas for Improvement", color = CoutureRose, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            result.weaknesses.forEach { w ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Close, null, tint = CoutureRose, modifier = Modifier.size(14.dp))
                                    Text(w, color = TextSecondary, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                // Interactive Improvement Suggestions
                if (result.suggestedReplacements.isNotEmpty()) {
                    WearWiseCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Outfit Improvement Suggestions", color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("Tap 'Swap' to replace an item with a recommended wardrobe piece and boost your score:", color = TextSecondary, fontSize = 12.sp)

                            result.suggestedReplacements.forEach { (current, replacement) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().background(CardElevated, RoundedCornerShape(8.dp)).padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Current: ${current.name}", color = CoutureRose, fontSize = 11.sp)
                                        Text("Suggested: ${replacement.name}", color = CoutureEmerald, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    TextButton(onClick = {
                                        viewModel.replaceItem(current, replacement)
                                        Toast.makeText(context, "Swapped for ${replacement.name}!", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Default.SwapHoriz, null, tint = RoyalElectricViolet, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Swap", color = RoyalElectricViolet, fontSize = 12.sp)
                                    }
                                }
                            }
                        }
                    }
                }

                // Action Buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            viewModel.saveOutfitToPlanner { success ->
                                if (success) Toast.makeText(context, "Outfit saved to planner!", Toast.LENGTH_SHORT).show()
                                else Toast.makeText(context, "Could not save outfit.", Toast.LENGTH_SHORT).show()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CardElevated),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CardBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Save to Planner", color = TextPrimary, fontSize = 12.sp)
                    }

                    Button(
                        onClick = onSendToTryOn,
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalElectricViolet),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Virtual Try-On", color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    if (showWardrobePicker) {
        AlertDialog(
            onDismissRequest = { showWardrobePicker = false },
            title = { Text("Select Wardrobe Item", color = TextPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(400.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (wardrobe.isEmpty()) {
                        Text("Your wardrobe is empty. Add pieces to your closet first.", color = TextSecondary, fontSize = 12.sp)
                    } else {
                        wardrobe.forEach { item ->
                            val isSelected = selectedItems.any { it.id == item.id }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) RoyalElectricViolet.copy(alpha = 0.2f) else CardElevated)
                                    .border(1.dp, if (isSelected) RoyalElectricViolet else CardBorder, RoundedCornerShape(8.dp))
                                    .clickable {
                                        viewModel.toggleItemSelection(item)
                                    }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                val img = item.imageUri ?: item.imageUrl ?: item.imageRes
                                Box(modifier = Modifier.size(48.dp).clip(RoundedCornerShape(6.dp)).background(CardElevated)) {
                                    if (img != null) {
                                        AsyncImage(img, item.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.name, color = TextPrimary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                    Text("${item.category} · ${item.color}", color = TextSecondary, fontSize = 11.sp)
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, null, tint = CoutureEmerald, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showWardrobePicker = false }) { Text("Done", color = RoyalElectricViolet) }
            },
            containerColor = DarkNavyBg
        )
    }
}

@Composable
private fun CalibrationRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, fontSize = 12.sp, color = TextSecondary)
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = TextPrimary, maxLines = 1)
    }
}
