# 当前 release 未开启混淆；若开启，需要为 Gson 反射模型保留字段名。
-keepattributes Signature, *Annotation*
-keep class org.example.mirrorchyan_ops.data.** { *; }
