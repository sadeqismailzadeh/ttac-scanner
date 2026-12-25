# R8 picks up consumer rules shipped by OkHttp, ML Kit, CameraX, Coil and Compose automatically.
# Add -keep rules here only if a release build crashes with ClassNotFound / NoSuchMethod.

# Optional TLS providers OkHttp looks for reflectively; not present on Android
-dontwarn org.bouncycastle.**
-dontwarn org.conscrypt.**
-dontwarn org.openjsse.**