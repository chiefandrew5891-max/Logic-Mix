package com.akynex.logicmix

import com.akynex.logicmix.core.audio.LocalUiFeedback
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import com.akynex.logicmix.domain.content.GameCategory
import com.akynex.logicmix.domain.content.GameStyle
import com.akynex.logicmix.domain.content.GameStylePrefs
import com.akynex.logicmix.domain.content.StartTarget
import com.akynex.logicmix.feature.gamestyle.GameStyleRoute
import com.akynex.logicmix.feature.gamestyle.StyleStep
import com.akynex.logicmix.feature.home.PrimaryAction
import com.akynex.logicmix.feature.arcade.ArcadeRoute
import com.akynex.logicmix.feature.home.StyleInfoScreen
import com.akynex.logicmix.feature.home.titleRes
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.CompositionLocalProvider
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.AndroidEntryPoint
import com.akynex.logicmix.core.audio.Sfx
import com.akynex.logicmix.core.audio.SoundEffectsController
import com.akynex.logicmix.core.data.SettingsRepository
import com.akynex.logicmix.core.designsystem.ThemeMode
import com.akynex.logicmix.core.locale.LocaleApplier
import javax.inject.Inject
import com.akynex.logicmix.core.designsystem.LogicMixTheme
import com.akynex.logicmix.domain.game.GameMode
import com.akynex.logicmix.feature.game.GameRoute
import com.akynex.logicmix.feature.home.ComingSoonScreen
import com.akynex.logicmix.feature.matchstick.MatchstickRoute
import com.akynex.logicmix.feature.orb.OrbRoute
import com.akynex.logicmix.feature.wordlogic.WordLogicRoute
import com.akynex.logicmix.feature.crossword.CrosswordRoute
import com.akynex.logicmix.feature.twodots.TwoDotsRoute
import com.akynex.logicmix.feature.visual.VisualRoute
import com.akynex.logicmix.feature.sudoku.SudokuRoute
import com.akynex.logicmix.feature.home.HomeRoute
import com.akynex.logicmix.feature.privacy.PrivacyPolicyScreen
import com.akynex.logicmix.feature.settings.SettingsScreen
import com.akynex.logicmix.feature.wordsearch.WordSearchRoute

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {
    @Inject lateinit var settings: SettingsRepository
    @Inject lateinit var sfx: SoundEffectsController
    @Inject lateinit var monetization: com.akynex.logicmix.core.monetization.Monetization
    @Inject lateinit var games: com.akynex.logicmix.core.games.GamesCoordinator
    @Inject lateinit var music: com.akynex.logicmix.core.audio.MusicController
    @Inject lateinit var review: com.akynex.logicmix.core.review.ReviewCoordinator
    @Inject lateinit var splashAudio: com.akynex.logicmix.core.audio.SplashAudio
    @Inject lateinit var helpIntro: com.akynex.logicmix.core.help.HelpIntroStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Cold start only: a recreated activity (rotation, process restore) has a saved state and skips the splash.
        val showSplashInitially = savedInstanceState == null
        if (!showSplashInitially) music.releaseAfterSplash()
        setContent {
            var showSplash by rememberSaveable { mutableStateOf(showSplashInitially) }
            var revealHome by remember { mutableStateOf(false) }
            var musicPending by remember { mutableStateOf(false) }
            // Music starts [MUSIC_DELAY_MS] after the home screen is fully visible, then fades in (MusicController).
            LaunchedEffect(musicPending) {
                if (musicPending) { kotlinx.coroutines.delay(HOME_FADE_IN_MS + MUSIC_DELAY_MS); music.releaseAfterSplash() }
            }
            val themeMode by settings.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            val language by settings.language.collectAsState(initial = null)
            LaunchedEffect(language) { language?.let { LocaleApplier.apply(it) } }
            // The help follows the language chosen inside LogicMix, not necessarily the phone's.
            val helpLanguage = language?.let { com.akynex.logicmix.core.locale.LanguageResolver.effective(it, com.akynex.logicmix.core.locale.SystemLocales.tags()).tag }
            val appBackground by settings.appBackground.collectAsState(initial = com.akynex.logicmix.core.designsystem.AppBackground.CLASSIC)
            LogicMixTheme(themeMode) {
              CompositionLocalProvider(com.akynex.logicmix.core.designsystem.LocalAppBackground provides appBackground) {
                val gameStyle by settings.gameStyle.collectAsState(initial = null)
                CompositionLocalProvider(
                    LocalUiFeedback provides sfx,
                    com.akynex.logicmix.core.help.LocalAppLanguageTag provides helpLanguage,
                    com.akynex.logicmix.core.help.LocalHelpIntroStore provides helpIntro,
                    com.akynex.logicmix.core.help.LocalHelpExampleRenderer provides com.akynex.logicmix.feature.visual.helpExampleRenderer,
                ) {
                    androidx.compose.foundation.layout.Box {
                        LogicMixNavigation(rememberNavController(), gameStyle, sfx, review, music)
                        com.akynex.logicmix.feature.levelup.LevelUpHost()
                        if (showSplash) {
                            BackHandler { }
                            com.akynex.logicmix.feature.splash.AnimatedSplashScreen(splashAudio) { showSplash = false; revealHome = true; musicPending = true }
                        }
                        if (revealHome) HomeReveal { revealHome = false }
                    }
                }
              }
            }
        }
        // After setContent: the consent form needs the window's content container to exist.
        if (savedInstanceState == null) monetization.gatherConsent(this)
    }

    // The review flow may only start while this screen is in front (no ad, consent form or other activity on top).
    override fun onResume() {
        super.onResume()
        review.attach(this)
        games.attach(this)
    }

    override fun onPause() {
        review.detach(this)
        games.detach(this)
        super.onPause()
    }
}

/**
 * Black screen over the home screen right after the splash; it fades out (0.85 s) so the home screen appears from
 * black. Touches are blocked meanwhile.
 */
@Composable
private fun HomeReveal(onDone: () -> Unit) {
    val alpha = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(0f, androidx.compose.animation.core.tween(HOME_FADE_IN_MS, easing = androidx.compose.animation.core.LinearEasing))
        onDone()
    }
    androidx.compose.foundation.layout.Box(
        androidx.compose.ui.Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { } }
            .graphicsLayer { this.alpha = alpha.value }
            .background(androidx.compose.ui.graphics.Color.Black)
    )
}

private const val HOME_FADE_IN_MS = 850
private const val MUSIC_DELAY_MS = 200L

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val COMING_SOON = "coming_soon"
    const val GAME = "game"
    const val GAME_TEST = "game_test/{test}"
    const val CAREER = "career"
    const val WORD_SEARCH = "word_search"
    const val SUDOKU = "sudoku"
    const val MATCHSTICKS = "matchsticks"
    const val ORB_LINES = "orb_lines"
    const val TWO_DOTS = "two_dots"
    const val WORD_LOGIC = "word_logic"
    const val WORD_LOGIC_DEBUG = "word_logic_debug"
    const val MINI_CROSSWORD = "mini_crossword"
    const val VISUAL_LOGIC = "visual_logic"
    const val CATEGORY_SOON = "category_soon/{category}"
    const val MECHANICAL_LOGIC = "mechanical_logic"
    const val GAME_STYLE = "game_style/{start}"
    const val STYLE_INFO = "style_info/{style}"
    const val ARCADE = "arcade"
    const val PRIVACY_POLICY = "privacy_policy"
    const val LEADERBOARDS = "leaderboards"

    fun gameStyle(start: StyleStep) = "game_style/${start.name}"
    fun styleInfo(style: GameStyle) = "style_info/${style.name}"

    /** Every category opens a real screen or an honest localized placeholder; none is a dead tap. */
    fun forCategory(category: GameCategory): String = when (category) {
        GameCategory.NUMBER_SEQUENCE -> GAME
        GameCategory.WORD_SEARCH -> WORD_SEARCH
        GameCategory.SUDOKU -> SUDOKU
        GameCategory.MATCHSTICK -> MATCHSTICKS
        GameCategory.ORB_LINES -> ORB_LINES
        GameCategory.TWO_DOTS -> TWO_DOTS
        GameCategory.WORD_LOGIC -> WORD_LOGIC
        GameCategory.MINI_CROSSWORD -> MINI_CROSSWORD
        GameCategory.VISUAL_LOGIC -> VISUAL_LOGIC
        // Foundation catalog in debug only; release keeps the Coming Soon screen.
        GameCategory.MECHANIC_LOGIC -> if (com.akynex.logicmix.BuildConfig.DEBUG) MECHANICAL_LOGIC else "category_soon/${category.name}"
        else -> "category_soon/${category.name}"
    }

    /** Category whose screen a route shows, for per-category music; null for menus and other screens. */
    fun categoryOf(route: String?): GameCategory? = when (route) {
        GAME, GAME_TEST -> GameCategory.NUMBER_SEQUENCE
        WORD_SEARCH -> GameCategory.WORD_SEARCH
        SUDOKU -> GameCategory.SUDOKU
        MATCHSTICKS -> GameCategory.MATCHSTICK
        ORB_LINES -> GameCategory.ORB_LINES
        TWO_DOTS -> GameCategory.TWO_DOTS
        WORD_LOGIC -> GameCategory.WORD_LOGIC
        MINI_CROSSWORD -> GameCategory.MINI_CROSSWORD
        VISUAL_LOGIC -> GameCategory.VISUAL_LOGIC
        else -> null
    }

    fun forTarget(target: StartTarget): String = when (target) {
        StartTarget.Default -> CAREER
        is StartTarget.Category -> forCategory(target.category)
        is StartTarget.StyleInfo -> styleInfo(target.style)
        StartTarget.Arcade -> ARCADE
    }
}

@Composable
private fun LogicMixNavigation(navController: NavHostController, gameStyle: GameStylePrefs?, sfx: SoundEffectsController, review: com.akynex.logicmix.core.review.ReviewCoordinator, music: com.akynex.logicmix.core.audio.MusicController) {
    // The selector is pushed once per launch for installs that have not completed it yet.
    var onboardingShown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(gameStyle?.onboardingDone) {
        if (gameStyle != null && !gameStyle.onboardingDone && !onboardingShown) {
            onboardingShown = true
            navController.navigate(Routes.gameStyle(StyleStep.STYLE))
        }
    }
    val openFromFlow: (StartTarget) -> Unit = { target ->
        navController.navigate(Routes.forTarget(target)) { popUpTo(Routes.HOME) }
    }
    // Pops only when there is a screen to return to, so a double tap can never empty the stack.
    val goBack: () -> Unit = {
        if (navController.previousBackStackEntry != null && navController.popBackStack()) sfx.play(Sfx.MENU_CLOSE)
    }
    val current by navController.currentBackStackEntryAsState()
    // Keyed by the route, so recomposition and rotation (same route) never re-trigger it.
    val route = current?.destination?.route
    LaunchedEffect(route) { if (route == Routes.HOME) review.onMainMenu() }
    LaunchedEffect(route) {
        music.setScope(com.akynex.logicmix.core.audio.MusicPlans.scopeForRoute(route, Routes.categoryOf(route)))
    }
    // Career переходит в другую категорию: заменяем текущий экран, не накапливая стек.
    val careerNav: com.akynex.logicmix.feature.home.CareerEntryViewModel = androidx.hilt.navigation.compose.hiltViewModel()
    LaunchedEffect(Unit) {
        careerNav.assignments.navigate.collect { cat ->
            val from = navController.currentBackStackEntry?.destination?.route ?: return@collect
            navController.navigate(Routes.forCategory(cat)) { popUpTo(from) { inclusive = true } }
        }
    }
    BackHandler(enabled = current?.destination?.route != Routes.HOME && navController.previousBackStackEntry != null, onBack = goBack)
    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeRoute(
                onPlay = { mode ->
                    sfx.play(Sfx.BUTTON_TAP)
                    navController.navigate(if (mode == GameMode.CAREER) Routes.CAREER else Routes.COMING_SOON)
                },
                onRewards = { sfx.play(Sfx.BUTTON_TAP); navController.navigate(Routes.COMING_SOON) },
                onSettings = { sfx.play(Sfx.BUTTON_TAP); navController.navigate(Routes.SETTINGS) },
                onLeaderboards = { sfx.play(Sfx.BUTTON_TAP); navController.navigate(Routes.LEADERBOARDS) },
                onCategory = { sfx.play(Sfx.BUTTON_TAP); navController.navigate(Routes.forCategory(it)) },
                onPrimary = { state ->
                    sfx.play(Sfx.BUTTON_TAP)
                    val target = StartTarget.resolve(state.primaryAction == PrimaryAction.CONTINUE, state.gameStyle, state.categories)
                    navController.navigate(Routes.forTarget(target))
                },
            )
        }
        composable(Routes.CAREER) {
            com.akynex.logicmix.feature.home.CareerEntryRoute(
                onOpen = { cat -> navController.navigate(Routes.forCategory(cat)) { popUpTo(Routes.CAREER) { inclusive = true } } },
                onChooseCategories = { navController.navigate(Routes.gameStyle(StyleStep.ARCADE)) { popUpTo(Routes.CAREER) { inclusive = true } } },
                onBack = { navController.popBackStack() },
            )
        }
        composable(Routes.GAME) {
            GameRoute(onBack = goBack, onOpenTest = if (com.akynex.logicmix.BuildConfig.DEBUG) ({ navController.navigate("game_test/1") }) else null)
        }
        // Debug-only test mode of Number Logic: the same screen and ViewModel, switched by the "test" argument.
        if (com.akynex.logicmix.BuildConfig.DEBUG) composable(Routes.GAME_TEST, arguments = listOf(navArgument("test") { type = NavType.StringType })) {
            GameRoute(onBack = goBack)
        }
        composable(Routes.WORD_SEARCH) {
            WordSearchRoute(onBack = goBack)
        }
        composable(Routes.SUDOKU) {
            SudokuRoute(onBack = goBack)
        }
        composable(Routes.ORB_LINES) {
            OrbRoute(onBack = goBack)
        }
        composable(Routes.TWO_DOTS) {
            TwoDotsRoute(onBack = goBack)
        }
        composable(Routes.WORD_LOGIC) {
            WordLogicRoute(onBack = goBack, onOpenDebug = { navController.navigate(Routes.WORD_LOGIC_DEBUG) })
        }
        if (com.akynex.logicmix.BuildConfig.WORD_LOGIC_DEBUG) composable(Routes.WORD_LOGIC_DEBUG) {
            com.akynex.logicmix.feature.wordlogic.ui.WordLogicDebugRoute(onBack = goBack)
        }
        composable(Routes.MINI_CROSSWORD) {
            CrosswordRoute(onBack = goBack)
        }
        composable(Routes.VISUAL_LOGIC) {
            VisualRoute(onBack = goBack, onOpenTest = if (com.akynex.logicmix.BuildConfig.DEBUG) ({ navController.navigate("visual_test/1") }) else null)
        }
        // Debug-only test mode of the old Visual Logic tasks.
        if (com.akynex.logicmix.BuildConfig.DEBUG) composable("visual_test/{test}", arguments = listOf(navArgument("test") { type = NavType.StringType })) {
            VisualRoute(onBack = goBack)
        }
        composable(Routes.MATCHSTICKS) {
            MatchstickRoute(onBack = goBack)
        }
        if (com.akynex.logicmix.BuildConfig.DEBUG) composable(Routes.MECHANICAL_LOGIC) {
            com.akynex.logicmix.feature.mechanical.MechanicalLogicRoute(onBack = goBack)
        }
        composable(Routes.CATEGORY_SOON, arguments = listOf(navArgument("category") { type = NavType.StringType })) { entry ->
            val category = GameCategory.entries.firstOrNull { it.name == entry.arguments?.getString("category") }
            ComingSoonScreen(onBack = goBack, categoryTitle = category?.titleRes())
        }
        composable(Routes.COMING_SOON) {
            ComingSoonScreen(onBack = goBack)
        }
        composable(Routes.GAME_STYLE, arguments = listOf(navArgument("start") { type = NavType.StringType })) { entry ->
            val start = StyleStep.entries.firstOrNull { it.name == entry.arguments?.getString("start") } ?: StyleStep.STYLE
            GameStyleRoute(start = start, onFinished = openFromFlow, onBack = goBack)
        }
        composable(Routes.ARCADE) {
            ArcadeRoute(
                onBack = goBack,
                onEditCategories = { navController.navigate(Routes.gameStyle(StyleStep.ARCADE)) },
            )
        }
        composable(Routes.STYLE_INFO, arguments = listOf(navArgument("style") { type = NavType.StringType })) { entry ->
            val style = GameStyle.fromStored(entry.arguments?.getString("style")) ?: GameStyle.ARCADE
            StyleInfoScreen(
                style = style,
                onHome = { navController.popBackStack(Routes.HOME, inclusive = false) },
                onPlayAvailable = { navController.navigate(Routes.CAREER) { popUpTo(Routes.HOME) } },
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                onBack = goBack,
                onGameStyleStep = { navController.navigate(Routes.gameStyle(it)) },
                onPrivacyPolicy = { navController.navigate(Routes.PRIVACY_POLICY) },
            )
        }
        composable(Routes.LEADERBOARDS) {
            com.akynex.logicmix.feature.leaderboard.LeaderboardScreen(onBack = goBack)
        }
        composable(Routes.PRIVACY_POLICY) {
            PrivacyPolicyScreen(onBack = goBack)
        }
    }
}
