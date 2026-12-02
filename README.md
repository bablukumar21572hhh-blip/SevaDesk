name: Build SevaDesk APK
on: [push]
jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '21'
          distribution: 'temurin'
      - name: Fix AI Studio Config
        run: |
          echo "GEMINI_API_KEY=dummy_key" > .env
          sed -i '/debugConfig/d' app/build.gradle.kts || true
      - uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.10.2'
      - name: Build Debug APK
        run: gradle assembleDebug --stacktrace
      - uses: actions/upload-artifact@v4
        with:
          name: SevaDesk-APK
          path: app/build/outputs/apk/debug/app-debug.apk
