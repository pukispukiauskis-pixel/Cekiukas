package lt.cekiukas.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import lt.cekiukas.app.data.model.CategoryCatalog

@Composable
fun CategoryIconCircle(
    category: String,
    size: Dp = 38.dp,
    iconSize: Dp = 20.dp,
    dimmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val def = CategoryCatalog.definitionFor(category)
    val baseColor = if (dimmed) def.color.copy(alpha = 0.45f) else def.color

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(baseColor.copy(alpha = if (dimmed) 0.10f else 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = def.icon,
            contentDescription = def.name,
            tint = baseColor,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun CategoryChipBadge(
    category: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val def = CategoryCatalog.definitionFor(category)
    val badgeModifier = if (onClick != null) {
        modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    } else {
        modifier
    }

    Surface(
        modifier = badgeModifier,
        shape = RoundedCornerShape(10.dp),
        color = def.color.copy(alpha = 0.14f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = def.icon,
                contentDescription = null,
                tint = def.color,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = def.name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = def.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CategoryPickerDialog(
    selectedCategory: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val normalizedSelected = CategoryCatalog.normalizeCategory(selectedCategory)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pasirinkite čekio kategoriją") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CategoryCatalog.categories.forEach { def ->
                    val isSelected = def.name == normalizedSelected
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(def.name) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            def.color.copy(alpha = 0.16f)
                        } else {
                            Color.Transparent
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CategoryIconCircle(
                                category = def.name,
                                size = 34.dp,
                                iconSize = 18.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = def.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                modifier = Modifier.weight(1f)
                            )
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Pasirinkta",
                                    tint = def.color
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Atšaukti")
            }
        }
    )
}
