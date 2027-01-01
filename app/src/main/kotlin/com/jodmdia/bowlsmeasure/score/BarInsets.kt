package com.jodmdia.bowlsmeasure.score

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.only
import androidx.compose.runtime.Composable

@Composable
internal fun WindowInsets.topAndSides(): PaddingValues = only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal).asPaddingValues()

@Composable
internal fun WindowInsets.bottomAndSides(): PaddingValues = only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal).asPaddingValues()
