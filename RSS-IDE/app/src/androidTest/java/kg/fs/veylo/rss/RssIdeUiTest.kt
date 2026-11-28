package kg.fs.veylo.rss

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kg.fs.veylo.rss.domain.ContentBlock
import kg.fs.veylo.rss.domain.DateValidity
import kg.fs.veylo.rss.domain.FeedPublication
import kg.fs.veylo.rss.domain.ThemeMode
import kg.fs.veylo.rss.domain.UserSettings
import kg.fs.veylo.rss.ui.components.navigation.FloatingGlassBottomNav
import kg.fs.veylo.rss.ui.components.navigation.PrimaryDestination
import kg.fs.veylo.rss.ui.screens.feed.FeedScreen
import kg.fs.veylo.rss.ui.screens.onboarding.OnboardingScreen
import kg.fs.veylo.rss.ui.theme.RssIdeTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RssIdeUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun onboarding_displays_seus_and_guest_actions() {
        var guestClicked = false
        composeRule.setContent {
            RssIdeTheme(settings = UserSettings()) {
                OnboardingScreen(
                    isAuthInProgress = false,
                    authErrorMessage = null,
                    onContinueWithSeus = {},
                    onContinueAsGuest = { guestClicked = true },
                    onOpenPrivacy = {},
                    onOpenTerms = {}
                )
            }
        }
        composeRule.onNodeWithText("RSS IDE").assertIsDisplayed()
        composeRule.onNodeWithText("Continue with S.EUS").assertIsDisplayed()
        composeRule.onNodeWithText("Continue as guest").performClick()
        assertTrue(guestClicked)
    }

    @Test
    fun feed_displays_publications_and_offline_indicator() {
        val samplePub = FeedPublication(
            publicationId = "https://s.eus/post/1",
            canonicalUrl = "https://s.eus/post/1",
            sourceUsername = "ilove",
            authorDisplayName = "Ilov",
            authorAvatarUrl = null,
            authorNamePerk = null,
            authorGrowthLevel = 1,
            authorGrowthName = "Qi Refining",
            authorGrowthBadgeUrl = null,
            title = "Example publication",
            summary = "Complete publication content.",
            blocks = listOf(ContentBlock.Paragraph("Complete publication content.")),
            publishedAtMillis = 1_700_000_000_000L,
            dateValidity = DateValidity.EXACT,
            firstDetectedAtMillis = 1_700_000_000_000L,
            categories = listOf("Android"),
            mediaUrls = emptyList(),
            isRead = false,
            isArchived = false
        )

        composeRule.setContent {
            RssIdeTheme(settings = UserSettings(themeMode = ThemeMode.AMOLED)) {
                FeedScreen(
                    publications = listOf(samplePub),
                    currentAccount = null,
                    unreadNotificationsCount = 2,
                    isRefreshing = false,
                    isInitialLoading = false,
                    isOnline = false,
                    allowNetworkImages = false,
                    syncErrorMessage = null,
                    listState = rememberLazyListState(),
                    onRefresh = {},
                    onOpenNotifications = {},
                    onOpenProfileTab = {},
                    onOpenExploreTab = {},
                    onOpenManualSubscribe = {},
                    onOpenAuthorProfile = {},
                    onOpenPublicationDetail = {},
                    onOpenOriginalUrl = {},
                    onSharePublication = {}
                )
            }
        }

        composeRule.onNodeWithText("Offline mode — showing cached content").assertIsDisplayed()
        composeRule.onNodeWithText("Example publication").assertIsDisplayed()
        composeRule.onNodeWithText("@ilove").assertIsDisplayed()
    }

    @Test
    fun floating_glass_bottom_nav_switches_destinations() {
        var selected = PrimaryDestination.FEED
        composeRule.setContent {
            RssIdeTheme(settings = UserSettings()) {
                FloatingGlassBottomNav(
                    selectedDestination = selected,
                    visible = true,
                    onSelect = { selected = it }
                )
            }
        }
        composeRule.onNodeWithText("Explore").performClick()
        assertEquals(PrimaryDestination.EXPLORE, selected)
    }
}
