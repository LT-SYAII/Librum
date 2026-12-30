# Librum reads its classes directly, so the default optimised rules are enough.

# ML Kit discovers its component registrars by class name from manifest metadata and creates
# them reflectively. R8 must keep both the class and its no-argument constructor.
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
}
