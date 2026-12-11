# R8 rules for release builds. AndroidX, Compose and the Car App library ship their own rules.

# Keep file names and line numbers so crash stack traces stay readable.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Elm327 calls BluetoothDevice.createRfcommSocket(int) by reflection. That is a framework
# class, so R8 never renames it and no rule is needed.
