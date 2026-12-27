# Open-JARVIS-Next ProGuard Rules
-keepattributes *Annotation*
-keep class kotlinx.serialization.** { *; }
-keep class com.openjarvis.next.agent.ActionPlan { *; }
-keep class com.openjarvis.next.agent.PlannedAction { *; }
-keep class com.openjarvis.next.llm.** { *; }
-dontwarn okhttp3.**
-dontwarn okio.**
