# OmniCode AI runtime changes (4.1.0 source patch)

## Bundled AI tools
- GitHub Actions installs OmniRoute 3.8.54 and OpenCode CLI in a Linux ARM64 runner.
- The install scripts are enabled so OpenCode's platform-specific ARM64 CLI is installed during CI.
- The resulting `ai_node_bundle.tar.gz` is attached to the APK as an asset.
- App runtime extracts the bundle into Ubuntu `/usr/lib/node_modules` and verifies both CLIs.
- Runtime no longer runs `npm install -g omniroute` or `npm install -g opencode-ai` as a fallback. If the APK bundle is missing or invalid, setup fails clearly rather than trying to install AI packages on the phone.

## Background runtime
- Added `RuntimeForegroundService` with Android foreground notification and Start/Stop actions.
- Home and Runtime screens start/stop the service, which manages Ubuntu setup, OmniRoute and OpenCode.
- Activity and service use a single `RuntimeManagerProvider` manager instance.
- Service is declared as `specialUse` foreground service with its subtype and Android 13+ notification permission.

## Reliability changes
- Ubuntu readiness requires the complete `.stack_verified_v6` marker and package files; rootfs alone is no longer marked fully ready.
- OmniRoute/OpenCode package and CLI files are checked before setup is marked successful.
- OpenCode startup checks port 4096 and process exit instead of immediately reporting Running.
- OpenCode and OmniRoute launch commands no longer contain npm-install fallback logic.
- Coding-agent progress callbacks are dispatched on the Main dispatcher.
- Workspace listing, reading, writing and deleting are moved off the UI thread; file editor limits reads to 2 MiB and protects paths inside workspace.
- GitHub push flow checks whether remote `main` exists, fetches/merges it before push, and never force-pushes.
- Version bumped to 4.1.0 / versionCode 5.

## First run
The APK includes OmniRoute/OpenCode, but the app still needs a first-run Ubuntu/PRoot setup and base Node.js/tools setup. Press **Prepare & Start Background AI Runtime** once while online. This is not a separate OmniRoute/OpenCode installation step.

## Build note
The workflow builds the AI bundle on `ubuntu-24.04-arm` and the APK on `ubuntu-latest`. The bundle job verifies both CLI commands on ARM64 Linux. Android device runtime behavior still needs testing on the actual phone; CI build success alone does not prove PRoot works on every Android 16/OEM build.
