/*
 * Copyright (C) 2025-2026 The AviumUI Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.avium.lockscreenedit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import org.avium.lockscreenedit.edit.LockscreenEditScreen
import org.avium.lockscreenedit.list.LockscreenListScreen
import org.avium.lockscreenedit.ui.theme.LockScreenEditTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LockScreenEditTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    val navController = rememberNavController()
                    NavHost(
                        navController = navController,
                        startDestination = "list",
                        enterTransition = {
                            slideInHorizontally(
                                initialOffsetX = { fullWidth -> fullWidth / 6 },
                                animationSpec = tween(durationMillis = 320),
                            ) + fadeIn(animationSpec = tween(durationMillis = 260)) +
                                scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = tween(durationMillis = 320),
                                )
                        },
                        exitTransition = {
                            fadeOut(animationSpec = tween(durationMillis = 180)) +
                                scaleOut(
                                    targetScale = 0.96f,
                                    animationSpec = tween(durationMillis = 260),
                                )
                        },
                        popEnterTransition = {
                            fadeIn(animationSpec = tween(durationMillis = 240)) +
                                scaleIn(
                                    initialScale = 0.96f,
                                    animationSpec = tween(durationMillis = 280),
                                )
                        },
                        popExitTransition = {
                            slideOutHorizontally(
                                targetOffsetX = { fullWidth -> fullWidth / 6 },
                                animationSpec = tween(durationMillis = 260),
                            ) + fadeOut(animationSpec = tween(durationMillis = 200))
                        },
                    ) {
                        composable("list") {
                            LockscreenListScreen(navController, activity = this@MainActivity)
                        }
                        composable(
                            "edit/{styleId}",
                            arguments = listOf(navArgument("styleId") { type = NavType.IntType }),
                        ) { backStackEntry ->
                            val styleId = backStackEntry.arguments?.getInt("styleId") ?: 0
                            LockscreenEditScreen(
                                navController = navController,
                                styleId = styleId,
                                onApplied = { finish() },
                            )
                        }
                    }
                }
            }
        }
    }
}
