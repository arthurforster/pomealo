-dontwarn org.slf4j.**
-dontwarn okhttp3.internal.platform.**
-keepattributes *Annotation*, InnerClasses, Signature

# rememberNavBackStack finds the serializers of the routes by their class name.
-keep class app.mealie.client.ui.Route { *; }
-keep class app.mealie.client.ui.Route$* { *; }
