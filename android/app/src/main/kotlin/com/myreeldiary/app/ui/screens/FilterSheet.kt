package com.myreeldiary.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.myreeldiary.app.data.FilterState
import com.myreeldiary.app.ui.MainViewModel
import com.myreeldiary.app.ui.components.SectionDividerLabel
import com.myreeldiary.app.ui.theme.LocalReelColors

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(viewModel: MainViewModel, onDismiss: () -> Unit) {
    val c = LocalReelColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val moviesMap by viewModel.moviesMap.collectAsState()
    val current by viewModel.filters.collectAsState()

    val allGenres = remember(moviesMap) { moviesMap.values.flatMap { it.genre }.toSortedSet() }
    val allDecades = remember(moviesMap) { moviesMap.values.mapNotNull { it.year?.let { y -> (y / 10) * 10 } }.toSortedSet(reverseOrder()) }
    val allLanguages = remember(moviesMap) { moviesMap.values.mapNotNull { it.language?.takeIf(String::isNotBlank) }.toSortedSet() }

    var genres by remember(current) { mutableStateOf(current.genres) }
    var decades by remember(current) { mutableStateOf(current.decades) }
    var yearMin by remember(current) { mutableStateOf(current.yearMin?.toString().orEmpty()) }
    var yearMax by remember(current) { mutableStateOf(current.yearMax?.toString().orEmpty()) }
    var ratingMin by remember(current) { mutableStateOf(current.ratingMin?.toString().orEmpty()) }
    var ratingMax by remember(current) { mutableStateOf(current.ratingMax?.toString().orEmpty()) }
    var language by remember(current) { mutableStateOf(current.language) }
    var unratedOnly by remember(current) { mutableStateOf(current.unratedOnly) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = c.cardTop,
        contentColor = c.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Filters", fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 24.sp, color = c.brassLight)

            SectionDividerLabel("Genres")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                allGenres.forEach { g ->
                    val sel = g in genres
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (sel) c.brass else c.surface)
                            .border(1.dp, if (sel) c.brassLight else c.border, RoundedCornerShape(20.dp))
                            .clickable { genres = if (sel) genres - g else genres + g }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text(g, color = if (sel) c.inkOnBrass else c.textDim, fontSize = 12.sp)
                    }
                }
            }

            SectionDividerLabel("Decade")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                allDecades.forEach { d ->
                    val sel = d in decades
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (sel) c.brass else c.surface)
                            .border(1.dp, if (sel) c.brassLight else c.border, RoundedCornerShape(20.dp))
                            .clickable { decades = if (sel) decades - d else decades + d }
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text("${d}s", color = if (sel) c.inkOnBrass else c.textDim, fontSize = 12.sp)
                    }
                }
            }

            if (allLanguages.isNotEmpty()) {
                SectionDividerLabel("Language")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allLanguages.forEach { lang ->
                        val sel = language == lang
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (sel) c.brass else c.surface)
                                .border(1.dp, if (sel) c.brassLight else c.border, RoundedCornerShape(20.dp))
                                .clickable { language = if (sel) "" else lang }
                                .padding(horizontal = 11.dp, vertical = 6.dp)
                        ) {
                            Text(lang, color = if (sel) c.inkOnBrass else c.textDim, fontSize = 12.sp)
                        }
                    }
                }
            }

            SectionDividerLabel("Year Range")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = yearMin, onValueChange = { yearMin = it.filter(Char::isDigit) }, label = { Text("Min") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = yearMax, onValueChange = { yearMax = it.filter(Char::isDigit) }, label = { Text("Max") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            SectionDividerLabel("Rating Range")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(value = ratingMin, onValueChange = { ratingMin = it }, label = { Text("Min (1-10)") }, singleLine = true, modifier = Modifier.weight(1f))
                OutlinedTextField(value = ratingMax, onValueChange = { ratingMax = it }, label = { Text("Max (1-10)") }, singleLine = true, modifier = Modifier.weight(1f))
            }

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { unratedOnly = !unratedOnly }) {
                Checkbox(checked = unratedOnly, onCheckedChange = { unratedOnly = it })
                Text("Only unrated watched movies", color = c.textPrimary, fontSize = 13.sp)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { viewModel.applyFilters(FilterState()) },
                    modifier = Modifier.weight(1f)
                ) { Text("Clear All", color = c.textDim) }
                Button(
                    onClick = {
                        viewModel.applyFilters(
                            FilterState(
                                genres = genres,
                                decades = decades,
                                yearMin = yearMin.toIntOrNull(),
                                yearMax = yearMax.toIntOrNull(),
                                ratingMin = ratingMin.toDoubleOrNull(),
                                ratingMax = ratingMax.toDoubleOrNull(),
                                language = language,
                                unratedOnly = unratedOnly
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.brass, contentColor = c.inkOnBrass),
                    modifier = Modifier.weight(1f)
                ) { Text("Apply Filters", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
