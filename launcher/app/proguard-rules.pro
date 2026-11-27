# Our own classes stay whole and keep their names: ShellMain is started by class name through app_process, and
# the manifest and layouts name the rest. Only unused library code and resources are removed.
-keep class com.gathin.tvhome.** { *; }
-dontobfuscate
