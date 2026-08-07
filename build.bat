@echo off
set ANDROID_HOME=C:/Users/kbugg/AppData/Local/Android/Sdk
set JAVA_HOME=C:/Program Files/Microsoft/jdk-21.0.11.10-hotspot
set ANDROID_SDK_ROOT=C:/Users/kbugg/AppData/Local/Android/Sdk
cd /d E:/Echo/Kusical
E:/Echo/Kusical/gradlew.bat :app:assembleUniversalFossDebug --no-daemon