package com.smokey7428.weatherdashboard.ui.sections

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.smokey7428.weatherdashboard.data.PlaceRef
import com.smokey7428.weatherdashboard.ui.SectionCard
import com.smokey7428.weatherdashboard.ui.WxColors

/* Saved places, kept on this device by Store. Tapping a chip loads that place;
 * the ✕ removes it. The star on the location card adds or removes the current
 * place. Nothing here is sent anywhere. */
@Composable
fun FavoritesCard(
    favorites: List<PlaceRef>,
    onLoad: (PlaceRef) -> Unit,
    onRemove: (PlaceRef) -> Unit,
    modifier: Modifier = Modifier
) {
    if (favorites.isEmpty()) return
    SectionCard("Favourites", modifier) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(favorites, key = { "${it.lat},${it.lon},${it.name}" }) { place ->
                FavoriteChip(place, onLoad, onRemove)
            }
        }
    }
}

@Composable
private fun FavoriteChip(
    place: PlaceRef,
    onLoad: (PlaceRef) -> Unit,
    onRemove: (PlaceRef) -> Unit
) {
    val shape = RoundedCornerShape(50)
    Row(
        Modifier
            .height(48.dp)
            .clip(shape)
            .background(WxColors.Card2)
            .border(1.dp, WxColors.Line, shape)
    ) {
        Column(
            Modifier
                .fillMaxHeight()
                .clickable { onLoad(place) }
                .padding(start = 14.dp, end = 10.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                place.name.ifBlank { "Saved place" },
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = WxColors.Tx,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (place.region.isNotBlank()) {
                Text(
                    place.region,
                    fontSize = 10.sp,
                    color = WxColors.Tx2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Box(Modifier.fillMaxHeight().width(1.dp).background(WxColors.Line))
        Box(
            Modifier
                .fillMaxHeight()
                .clickable { onRemove(place) }
                .semantics {
                    contentDescription = "Remove ${place.name} from favourites"
                }
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center
        ) {
            Text("✕", fontSize = 12.sp, color = WxColors.Tx2)
        }
    }
}
