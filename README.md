# XOBOOK (Android 9+)

Lector de PDF ligero (Kotlin + Views) con estantería de madera, portadas reales,
animación de sacar/abrir el libro, efecto de pasar página, anotaciones por página
(lápiz, subrayador, post-its, goma), tipografías (Arial, Times, Fast Sans),
tema claro/oscuro, B&N, grano tipo Kindle, antimareo, filtros de daltonismo,
español/inglés, progreso por libro y monedas (+5 al llegar al 100%).

## Compilar en GitHub
1. Sube el contenido de esta carpeta a la raíz de tu repositorio.
2. Ve a **Actions → Build XOBOOK APK** (corre solo con cada push).
3. Descarga el APK en **Artifacts → XOBOOK-debug-apk**.

## Lector
- **PDF** (por defecto): el libro tal cual, página por página (PdfRenderer, bajo consumo de RAM).
- **Aa**: modo texto con tu tipografía; las anotaciones se hacen en modo PDF.
