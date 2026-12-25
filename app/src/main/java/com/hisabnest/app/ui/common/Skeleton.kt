package com.hisabnest.app.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes

/**
 * Static skeleton rows shown while a list's first page loads,
 * instead of a bare spinner: the placeholder has the same shape
 * as a record row (icon box, two text lines, amount) so the
 * layout does not jump when data arrives. No shimmer animation
 * (the app avoids decorative motion); colours come from the
 * theme so dark/light/custom colour all stay readable.
 */
@Composable
fun SkeletonRecordRows(rows: Int = 6, modifier: Modifier = Modifier) {
    val block = MaterialTheme.colorScheme.onSurfaceVariant
        .copy(alpha = 0.18f)
    val card = MaterialTheme.colorScheme.surfaceVariant
        .copy(alpha = 0.35f)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clearAndSetSemantics { },
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        repeat(rows) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(card)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(block)
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Box(
                        Modifier
                            .fillMaxWidth(0.55f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(block)
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(
                        Modifier
                            .fillMaxWidth(0.38f)
                            .height(11.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(block)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    Modifier
                        .width(56.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(block)
                )
            }
        }
        Spacer(Modifier.height(Sizes.BottomBarClearance))
    }
}
