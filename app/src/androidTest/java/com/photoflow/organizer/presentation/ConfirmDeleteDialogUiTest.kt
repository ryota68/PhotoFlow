package com.photoflow.organizer.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.photoflow.organizer.presentation.components.ConfirmDeleteDialog
import com.photoflow.organizer.presentation.theme.PhotoFlowTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class ConfirmDeleteDialogUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun confirmDeleteDialog_displaysCountAndInvokesConfirmOnlyWhenClicked() {
        var confirmed = false
        var dismissed = false

        composeRule.setContent {
            PhotoFlowTheme {
                ConfirmDeleteDialog(
                    targetCount = 3,
                    isEmptyTrash = false,
                    onConfirm = { confirmed = true },
                    onDismiss = { dismissed = true }
                )
            }
        }

        composeRule.onNodeWithText("確定永久刪除 3 張照片？").assertIsDisplayed()
        composeRule.onNodeWithText("確認永久刪除").performClick()
        assertTrue(confirmed)
        assertTrue(!dismissed)
    }
}
