package com.kuuzeeai.mita

import androidx.compose.animation.*
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.TransformOrigin

private val abajo = TransformOrigin(0.5f, 1f)

/** Las pantallas suben desde abajo y se abren como una burbuja. */
fun burbujaEntra(): EnterTransition =
    scaleIn(spring(0.75f, 140f), 0.2f, abajo) + slideInVertically(spring(0.82f, 140f)) { it / 3 } + fadeIn(tween(260))

fun burbujaSale(): ExitTransition =
    scaleOut(tween(380), 0.2f, abajo) + slideOutVertically(tween(380)) { it / 3 } + fadeOut(tween(340))
