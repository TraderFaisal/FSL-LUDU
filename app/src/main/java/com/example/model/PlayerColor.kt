package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow

enum class PlayerColor(
    val title: String,
    val startIndex: Int,     // Track index on the 52-cell board
    val homeEntryIndex: Int, // The track index where token turns into home column
    val primaryColor: Color
) {
    RED("Red", 0, 50, LudoRed),
    GREEN("Green", 13, 11, LudoGreen),
    YELLOW("Yellow", 26, 24, LudoYellow),
    BLUE("Blue", 39, 37, LudoBlue);

    companion object {
        fun forPlayerCount(count: Int): List<PlayerColor> {
            return when (count) {
                2 -> listOf(RED, YELLOW)
                3 -> listOf(RED, GREEN, YELLOW)
                else -> listOf(RED, GREEN, YELLOW, BLUE)
            }
        }
    }
}
