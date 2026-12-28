package com.raihan.aiagent.data.workspace

import com.raihan.aiagent.domain.model.ProjectType

/**
 * Generates real, compilable starter project structures for Android (Kotlin + Compose),
 * Websites (HTML/CSS/JS & React/Tailwind), and Games (HTML5 Canvas 2D & Unity C# scaffold).
 */
object ProjectTemplates {

    fun generate(projectName: String, type: ProjectType): Map<String, String> {
        val cleanName = projectName.trim().ifBlank { "MyRaihanApp" }
        val pkgSegment = cleanName.lowercase().replace(Regex("[^a-z0-9]"), "").ifBlank { "myapp" }
        return when (type) {
            ProjectType.ANDROID -> androidComposeTemplate(cleanName, "com.example.$pkgSegment")
            ProjectType.WEBSITE -> websiteTemplate(cleanName)
            ProjectType.REACT_WEB -> reactTailwindTemplate(cleanName)
            ProjectType.GAME_HTML5 -> html5GameTemplate(cleanName)
            ProjectType.GAME_UNITY -> unityScaffoldTemplate(cleanName)
            ProjectType.BLANK -> mapOf(
                "README.md" to "# $cleanName\n\nCreated with RAIHAN AI AGENT.\n"
            )
        }
    }

    private fun androidComposeTemplate(name: String, pkg: String): Map<String, String> {
        val pkgPath = pkg.replace('.', '/')
        return mapOf(
            "settings.gradle.kts" to """
                pluginManagement {
                    repositories { google(); mavenCentral(); gradlePluginPortal() }
                }
                dependencyResolutionManagement {
                    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
                    repositories { google(); mavenCentral() }
                }
                rootProject.name = "$name"
                include(":app")
            """.trimIndent(),
            "build.gradle.kts" to """
                plugins {
                    id("com.android.application") version "8.7.2" apply false
                    id("org.jetbrains.kotlin.android") version "2.0.20" apply false
                    id("org.jetbrains.kotlin.plugin.compose") version "2.0.20" apply false
                }
            """.trimIndent(),
            "gradle.properties" to "org.gradle.jvmargs=-Xmx1536m\nandroid.useAndroidX=true\n",
            "app/build.gradle.kts" to """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                    id("org.jetbrains.kotlin.plugin.compose")
                }

                android {
                    namespace = "$pkg"
                    compileSdk = 34
                    defaultConfig {
                        applicationId = "$pkg"
                        minSdk = 26
                        targetSdk = 34
                        versionCode = 1
                        versionName = "1.0.0"
                    }
                    compileOptions {
                        sourceCompatibility = JavaVersion.VERSION_17
                        targetCompatibility = JavaVersion.VERSION_17
                    }
                    kotlinOptions { jvmTarget = "17" }
                    buildFeatures { compose = true }
                }

                dependencies {
                    val composeBom = platform("androidx.compose:compose-bom:2024.09.03")
                    implementation(composeBom)
                    implementation("androidx.core:core-ktx:1.13.1")
                    implementation("androidx.activity:activity-compose:1.9.3")
                    implementation("androidx.compose.ui:ui")
                    implementation("androidx.compose.material3:material3")
                    implementation("androidx.compose.ui:ui-tooling-preview")
                }
            """.trimIndent(),
            "app/src/main/AndroidManifest.xml" to """
                <?xml version="1.0" encoding="utf-8"?>
                <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                    <uses-permission android:name="android.permission.INTERNET" />
                    <application
                        android:allowBackup="true"
                        android:label="$name"
                        android:theme="@android:style/Theme.Material.NoActionBar">
                        <activity
                            android:name=".MainActivity"
                            android:exported="true">
                            <intent-filter>
                                <action android:name="android.intent.action.MAIN" />
                                <category android:name="android.intent.category.LAUNCHER" />
                            </intent-filter>
                        </activity>
                    </application>
                </manifest>
            """.trimIndent(),
            "app/src/main/java/$pkgPath/MainActivity.kt" to """
                package $pkg

                import android.os.Bundle
                import androidx.activity.ComponentActivity
                import androidx.activity.compose.setContent
                import androidx.compose.foundation.layout.*
                import androidx.compose.material3.*
                import androidx.compose.runtime.*
                import androidx.compose.ui.Alignment
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.unit.dp

                class MainActivity : ComponentActivity() {
                    override fun onCreate(savedInstanceState: Bundle?) {
                        super.onCreate(savedInstanceState)
                        setContent {
                            MaterialTheme(colorScheme = darkColorScheme()) {
                                Surface(modifier = Modifier.fillMaxSize()) {
                                    var count by remember { mutableIntStateOf(0) }
                                    Column(
                                        modifier = Modifier.fillMaxSize().padding(24.dp),
                                        verticalArrangement = Arrangement.Center,
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text("$name", style = MaterialTheme.typography.headlineMedium)
                                        Spacer(Modifier.height(12.dp))
                                        Text("Built with RAIHAN AI AGENT", style = MaterialTheme.typography.bodyMedium)
                                        Spacer(Modifier.height(24.dp))
                                        Button(onClick = { count++ }) {
                                            Text("Tapped ${'$'}count times")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            """.trimIndent(),
            "README.md" to "# $name\n\nGenerated Android Kotlin + Jetpack Compose project.\nBuild with Gradle or RAIHAN Cloud Build.\n"
        )
    }

    private fun websiteTemplate(name: String): Map<String, String> = mapOf(
        "index.html" to """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>$name</title>
              <link rel="stylesheet" href="style.css" />
            </head>
            <body>
              <main class="glass-card">
                <span class="badge">RAIHAN AI AGENT</span>
                <h1>$name</h1>
                <p>Responsive web app ready for live editing, preview, and ZIP export.</p>
                <button id="actionBtn">Click to Test</button>
                <p id="status" class="status"></p>
              </main>
              <script src="app.js"></script>
            </body>
            </html>
        """.trimIndent(),
        "style.css" to """
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body {
              min-height: 100vh;
              display: grid;
              place-items: center;
              font-family: system-ui, -apple-system, sans-serif;
              background: radial-gradient(circle at top, #102045, #060913 65%);
              color: #eaf2ff;
              padding: 20px;
            }
            .glass-card {
              width: min(520px, 100%);
              padding: 32px;
              border-radius: 24px;
              background: rgba(255, 255, 255, 0.06);
              border: 1px solid rgba(0, 240, 255, 0.35);
              box-shadow: 0 0 40px rgba(0, 240, 255, 0.14);
              backdrop-filter: blur(18px);
              text-align: center;
            }
            .badge {
              display: inline-block;
              padding: 4px 12px;
              border-radius: 999px;
              font-size: 11px;
              letter-spacing: 0.12em;
              background: rgba(0, 240, 255, 0.15);
              color: #00f0ff;
              margin-bottom: 16px;
            }
            h1 { font-size: 2rem; margin-bottom: 12px; }
            p { opacity: 0.85; line-height: 1.5; margin-bottom: 20px; }
            button {
              padding: 12px 24px;
              border-radius: 12px;
              border: none;
              font-weight: 600;
              cursor: pointer;
              background: linear-gradient(135deg, #00f0ff, #7b61ff);
              color: #060913;
            }
            .status { margin-top: 16px; color: #00ffa3; min-height: 20px; }
        """.trimIndent(),
        "app.js" to """
            let clicks = 0;
            document.getElementById('actionBtn').addEventListener('click', () => {
              clicks++;
              document.getElementById('status').textContent = `Interactive JavaScript works! Click count: ${'$'}{clicks}`;
            });
        """.trimIndent()
    )

    private fun reactTailwindTemplate(name: String): Map<String, String> = mapOf(
        "package.json" to """
            {
              "name": "${name.lowercase().replace(Regex("[^a-z0-9-]"), "-")}",
              "private": true,
              "version": "1.0.0",
              "type": "module",
              "scripts": {
                "dev": "vite",
                "build": "vite build",
                "preview": "vite preview"
              },
              "dependencies": {
                "react": "^18.3.1",
                "react-dom": "^18.3.1"
              },
              "devDependencies": {
                "@vitejs/plugin-react": "^4.3.1",
                "autoprefixer": "^10.4.20",
                "postcss": "^8.4.47",
                "tailwindcss": "^3.4.13",
                "typescript": "^5.6.2",
                "vite": "^5.4.8"
              }
            }
        """.trimIndent(),
        "index.html" to """
            <!doctype html>
            <html lang="en">
              <head>
                <meta charset="UTF-8" />
                <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                <title>$name</title>
              </head>
              <body class="bg-slate-950 text-slate-100">
                <div id="root"></div>
                <script type="module" src="/src/main.tsx"></script>
              </body>
            </html>
        """.trimIndent(),
        "src/main.tsx" to """
            import React from 'react';
            import { createRoot } from 'react-dom/client';
            import App from './App';
            import './index.css';

            createRoot(document.getElementById('root')!).render(
              <React.StrictMode><App /></React.StrictMode>
            );
        """.trimIndent(),
        "src/App.tsx" to """
            import React, { useState } from 'react';

            export default function App() {
              const [count, setCount] = useState(0);
              return (
                <main className="min-h-screen flex items-center justify-center p-6">
                  <div className="max-w-md w-full rounded-3xl border border-cyan-400/30 bg-white/5 p-8 text-center backdrop-blur">
                    <h1 className="text-3xl font-bold text-cyan-300">$name</h1>
                    <p className="mt-3 text-slate-300">React + TypeScript + Tailwind starter generated by RAIHAN AI AGENT.</p>
                    <button
                      className="mt-6 rounded-xl bg-gradient-to-r from-cyan-400 to-violet-500 px-6 py-3 font-semibold text-slate-950"
                      onClick={() => setCount((c) => c + 1)}
                    >
                      Count: {count}
                    </button>
                  </div>
                </main>
              );
            }
        """.trimIndent(),
        "src/index.css" to "@tailwind base;\n@tailwind components;\n@tailwind utilities;\n"
    )

    private fun html5GameTemplate(name: String): Map<String, String> = mapOf(
        "index.html" to """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no" />
              <title>$name — HTML5 Game</title>
              <style>
                * { box-sizing: border-box; margin: 0; }
                body { background: #050814; color: #fff; font-family: system-ui; overflow: hidden; display: flex; flex-direction: column; align-items: center; }
                header { padding: 10px; font-weight: 700; color: #00f0ff; letter-spacing: 0.08em; }
                canvas { border: 1px solid rgba(0,240,255,0.4); border-radius: 12px; touch-action: none; max-width: 96vw; }
              </style>
            </head>
            <body>
              <header>$name • Score: <span id="score">0</span></header>
              <canvas id="game" width="360" height="520"></canvas>
              <script src="game.js"></script>
            </body>
            </html>
        """.trimIndent(),
        "game.js" to """
            const canvas = document.getElementById('game');
            const ctx = canvas.getContext('2d');
            const scoreEl = document.getElementById('score');

            let score = 0;
            let playerX = canvas.width / 2;
            const orbs = [];

            function spawnOrb() {
              orbs.push({ x: 20 + Math.random() * (canvas.width - 40), y: -12, r: 10, vy: 2 + Math.random() * 2 });
            }

            canvas.addEventListener('pointermove', (e) => {
              const rect = canvas.getBoundingClientRect();
              playerX = ((e.clientX - rect.left) / rect.width) * canvas.width;
            });

            function loop() {
              ctx.fillStyle = '#070c1e';
              ctx.fillRect(0, 0, canvas.width, canvas.height);

              // Player paddle
              ctx.fillStyle = '#00f0ff';
              ctx.fillRect(playerX - 42, canvas.height - 34, 84, 14);

              // Falling orbs
              for (let i = orbs.length - 1; i >= 0; i--) {
                const o = orbs[i];
                o.y += o.vy;
                ctx.beginPath();
                ctx.arc(o.x, o.y, o.r, 0, Math.PI * 2);
                ctx.fillStyle = '#ff2ea6';
                ctx.fill();

                if (o.y + o.r >= canvas.height - 34 && o.y < canvas.height - 10 && Math.abs(o.x - playerX) <= 46) {
                  score++;
                  scoreEl.textContent = String(score);
                  orbs.splice(i, 1);
                } else if (o.y > canvas.height + 20) {
                  orbs.splice(i, 1);
                }
              }
              requestAnimationFrame(loop);
            }

            setInterval(spawnOrb, 800);
            loop();
        """.trimIndent()
    )

    private fun unityScaffoldTemplate(name: String): Map<String, String> = mapOf(
        "Assets/Scripts/PlayerController.cs" to """
            using UnityEngine;

            public class PlayerController : MonoBehaviour
            {
                public float moveSpeed = 6f;

                void Update()
                {
                    float h = Input.GetAxis("Horizontal");
                    float v = Input.GetAxis("Vertical");
                    Vector3 delta = new Vector3(h, 0f, v) * (moveSpeed * Time.deltaTime);
                    transform.Translate(delta);
                }
            }
        """.trimIndent(),
        "README.md" to """
            # $name (Unity Project Scaffold)

            Note: Building a Unity binary requires the Unity Editor/Engine installed on a desktop or dedicated CI runner.
            RAIHAN AI AGENT generates C# gameplay scripts and project structure ready to import into Unity.
        """.trimIndent()
    )
}
