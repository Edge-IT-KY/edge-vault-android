package com.bitwarden.ui.platform.theme.shape

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.unit.dp

/**
 * The default [BitwardenShapes] for the app.
 *
 * Edge IT Vault: softer, rounder corners on cards, callouts, menus and snackbars.
 */
val bitwardenShapes: BitwardenShapes = BitwardenShapes(
    actionCard = RoundedCornerShape(size = 20.dp),
    badge = RoundedCornerShape(size = 12.dp),
    bottomSheet = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    button = CircleShape,
    coachmark = RoundedCornerShape(size = 16.dp),
    content = RoundedCornerShape(size = 18.dp),
    contentBottom = RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp),
    contentMiddle = RectangleShape,
    contentTop = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
    dialog = RoundedCornerShape(size = 28.dp),
    fab = CircleShape,
    fabItem = RoundedCornerShape(size = 16.dp),
    infoCallout = RoundedCornerShape(size = 16.dp),
    menu = RoundedCornerShape(size = 14.dp),
    progressIndicator = CircleShape,
    row = RectangleShape,
    segmentedControl = CircleShape,
    snackbar = RoundedCornerShape(size = 16.dp),
    favicon = CircleShape,
)
