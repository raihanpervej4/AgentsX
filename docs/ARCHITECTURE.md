# Architecture — RAIHAN AI AGENT (Ultimate Edition)

```mermaid
flowchart LR
    UI["Jetpack Compose UI (Material 3, Liquid Glass)"] --> VM["MainViewModel (MVVM StateFlow)"]
    VM --> Repo["RaihanRepository"]
    Repo --> Room["Room DB (Projects, Chats, Memory, Builds)"]
    Repo --> Vault["SecureStore (AES-256 Keystore)"]
    Repo --> WS["ProjectWorkspaceManager (Sandboxed Local FS)"]
    Repo --> Gemini["GeminiClient (REST + SSE + Tool Calling)"]
    Repo --> Agent["AgentEngine (Autonomous Plan -> Tool -> Fix Loop)"]
    Agent --> WS
    Agent --> Backend["BackendClient (HTTPS + Bearer Auth)"]
    Backend --> Node["Node.js / TypeScript Backend"]
    Node --> Sandbox["Sandboxed Terminal Runner"]
    Node --> Builder["Cloud Android Gradle Builder (Docker)"]
    Node --> GH["GitHub REST / OAuth API"]
    Repo --> Firebase["Firebase Auth REST + Firestore/Storage Rules"]
```

## Security Guarantees
- Zero hardcoded API keys, tokens, or OAuth secrets anywhere in source control.
- Sensitive credentials live only in Android Keystore `EncryptedSharedPreferences` (`AES256_GCM` / `AES256_SIV`).
- Local workspace file access enforces canonical path boundary checks (blocks `../` traversal).
- Backend terminal executes allowlisted commands with `shell: false`, strict timeouts, output caps, and no chaining/redirection.
- Destructive agent actions (`delete_file`, `run_terminal`) pause for explicit user approval when enabled in Settings.
- Cloud APK uploads enforce ZIP-slip protection, entry-count caps, and uncompressed-size limits.
