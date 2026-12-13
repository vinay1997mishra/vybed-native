package com.vybed.app.ui.components

import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.vybed.app.data.assetBaseUrl
import com.vybed.app.data.buildAssetUrl

/**
 * Role tag on the ID (Coin Seller / Merchant / CS / CS Leader /
 * Admin / Official) — ONE shared composable, used wherever the
 * name/ID shows; never duplicated per screen.
 *
 * Same design as shown before (transparent 3D pill PNG, gold coin
 * for Coin Seller): `tags/role-<slug>.png` on the asset base.
 * Height follows the neighbouring text (Flutter parity:
 * fontSize x 1.5, default 18dp); width from the image aspect.
 * No tag assigned -> renders nothing.
 */
private val ROLE_TAG_SLUGS = setOf(
    "coin-seller", "cs", "cs-leader", "merchant", "admin", "official",
)

/** Asset URL for a role-tag slug, or null when unknown/empty. */
fun roleTagUrl(slug: String?): String? {
    val key = slug?.trim()?.lowercase().orEmpty()
    if (key !in ROLE_TAG_SLUGS) return null
    return buildAssetUrl(assetBaseUrl, "tags/role-$key.png")
        .takeIf { it.isNotEmpty() }
}

@Composable
fun RoleTagImage(
    roleTag: String?,
    modifier: Modifier = Modifier,
    height: Dp = 18.dp,
) {
    val url = roleTagUrl(roleTag) ?: return
    AsyncImage(
        model = url,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.height(height),
    )
}
