[README.md](https://github.com/user-attachments/files/36159184/README.md)
# TALKI

**TALKI** es una aplicación Android de **comunicación aumentativa y alternativa (CAA)** basada en pictogramas. Permite construir frases pulsando imágenes y las dice en voz alta, para ayudar a personas con dificultades de comunicación oral.

Proyecto del ciclo de Grado Superior de Telecomunicaciones, Salesianos Burgos.

## Descarga

Descarga el APK de la última versión:

**https://github.com/marinariberas/TALKI/releases/latest**

Cómo instalarla:

1. Abre el enlace desde el móvil Android y descarga `TALKI.apk`.
2. Al abrir el archivo, Android puede pedir permiso para **instalar aplicaciones de origen desconocido**. Acéptalo solo para esta instalación.
3. Es posible que Play Protect muestre un aviso por tratarse de una aplicación que no viene de la tienda. Es normal en un proyecto educativo.

Requiere Android con voz en español instalada (Ajustes → Idioma → Salida de texto a voz).

## Funciones

- **Pictogramas por categorías**: alimentos, emociones, salud, lugares, transporte, personas, acciones, comunicación, palabras, saludos y la carpeta *Cosas* (objetos, ropa, colores, colegio y números).
- **Barra de frase**: se construye la frase con los pictogramas y se dice con la voz del móvil.
- **Gramática automática**: conjuga los verbos, ajusta artículos y preposiciones (por ejemplo, *Yo + Jugar + Amigo* → "Yo juego con el amigo").
- **Números**: varios números seguidos forman uno solo (*Uno + Tres* → 13, "trece").
- **Frases**: frases hechas que vienen con la aplicación, frases propias guardadas y frases personales con el nombre y los contactos de emergencia.
- **Español e inglés**.
- **Perfiles** con datos independientes para cada persona.
- **Emergencia**: botón discreto (se activa con pulsación larga) que dice un mensaje de ayuda, muestra una tarjeta con los datos importantes y abre el marcador con los contactos.
- **Accesibilidad**: temas normal, claro, oscuro, oscuro suave y de alto contraste; opciones de vibración, ampliación del pictograma y tiempo mínimo entre pulsaciones.
- **Funciona sin conexión** y guarda los datos solo en el móvil.


## Capturas

![Pantalla principal](capturas/principal.png)
![Frases](capturas/frases.png)


## Tecnología

- Android (Kotlin, vistas XML, Material 3)
- Datos de pictogramas, gramática y frases en archivos JSON (`app/src/main/assets`)
- Síntesis de voz del sistema (Android Text-to-Speech)

## Autores

- Marina Riberas
- Maria Cruz López
- José Escalona

Salesianos Burgos, Grado Superior de Telecomunicaciones.

## Créditos y licencias

Los pictogramas utilizados son propiedad del Gobierno de Aragón y han sido creados por Sergio Palao para **ARASAAC** (<https://arasaac.org>), que los distribuye bajo licencia **Creative Commons BY-NC-SA** (reconocimiento, no comercial, compartir igual).

TALKI es un proyecto educativo sin ánimo de lucro. No debe usarse con fines comerciales.
