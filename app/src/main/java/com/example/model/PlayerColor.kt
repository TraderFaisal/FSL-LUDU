package com.example.model

import androidx.compose.ui.graphics.Color
import com.example.ui.theme.LudoBlue
import com.example.ui.theme.LudoGreen
import com.example.ui.theme.LudoOrange
import com.example.ui.theme.LudoPurple
import com.example.ui.theme.LudoRed
import com.example.ui.theme.LudoYellow

enum class PlayerColor(
    val title: String,
    val startIndex: Int,     // Track index on the 52-cell board (or sector * 13 on 78-cell 6P board)
    val homeEntryIndex: Int, // The track index where token turns into home column on 4P board
    val primaryColor: Color
) {
    RED("Red", 0, 50, LudoRed),
    GREEN("Green", 13, 11, LudoGreen),
    YELLOW("Yellow", 26, 24, LudoYellow),
    BLUE("Blue", 39, 37, LudoBlue),
    PURPLE("Purple", 52, 50, LudoPurple),
    ORANGE("Orange", 65, 63, LudoOrange);

    val hexSectorIndex: Int
        get() = ordinal // 0..5

    companion object {
        fun forPlayerCount(count: Int): List<PlayerColor> {
            return when (count) {
                2 -> listOf(BLUE, GREEN)
                3 -> listOf(BLUE, RED, GREEN)
                4 -> listOf(BLUE, RED, GREEN, YELLOW)
                5 -> listOf(RED, GREEN, YELLOW, BLUE, PURPLE)
                6 -> listOf(RED, GREEN, YELLOW, BLUE, PURPLE, ORANGE)
                else -> listOf(BLUE, RED, GREEN, YELLOW)
            }
        }
    }
}
