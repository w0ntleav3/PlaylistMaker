package com.example.playlistmaker

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlaylistUiTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun navigationAndPlaylistCreation() {
        val name = "UI test ${System.currentTimeMillis()}"
        compose.onNodeWithText("Найди свой звук").assertIsDisplayed()
        compose.onNodeWithText("Моя музыка").performClick()
        compose.onNodeWithText("Плейлисты", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Новый плейлист").performClick()
        compose.onNodeWithText("Название").performTextInput(name)
        compose.onNodeWithText("Сохранить").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText(name).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText(name).performClick()
        compose.onNodeWithContentDescription("Удалить плейлист").performClick()
        compose.onNodeWithText("Удалить", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Настройки").performClick()
        compose.onNodeWithText("Оформление").assertIsDisplayed()
    }
}
