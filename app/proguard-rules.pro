-keepattributes Signature,*Annotation*,InnerClasses,EnclosingMethod
-keep class androidx.room.** { *; }
-keep class org.hilalcalendar.app.data.** { *; }
-keep class org.hilalcalendar.app.notifications.** { *; }
-keep class org.hilalcalendar.app.sync.** { *; }
-dontwarn net.zetetic.database.sqlcipher.**
# PDFBox Android's optional JPX image decoder is not bundled; app code extracts PDF text only.
-dontwarn com.gemalto.jp2.JP2Decoder
