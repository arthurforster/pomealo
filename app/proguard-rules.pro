-dontwarn org.slf4j.**
-dontwarn okhttp3.internal.platform.**
-keepattributes *Annotation*, InnerClasses, Signature

# rememberNavBackStack findet die Serializer der Routen über den Klassennamen.
-keep class app.mealie.client.ui.Route { *; }
-keep class app.mealie.client.ui.Route$* { *; }
