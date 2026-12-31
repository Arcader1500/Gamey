package com.gamey.offline.core.ui

import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val PillShape = CircleShape
val GameCardShape = RoundedCornerShape(20.dp)
val PreGameSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
val GameDialogShape = RoundedCornerShape(24.dp)

val PreGameSheetSpring: SpringSpec<Float> = spring(
    dampingRatio = 0.82f,
    stiffness = 380f
)

val GameyShapes = Shapes(
    small = PillShape,
    medium = RoundedCornerShape(16.dp),
    large = GameCardShape,
    extraLarge = RoundedCornerShape(28.dp)
)
