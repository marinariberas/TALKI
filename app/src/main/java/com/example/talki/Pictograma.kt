package com.example.talki

data class Pictograma(
    val id: Int,
    val nombre: String,
    val categoria: String,
    val imagen: String
)

data class Categoria(
    val nombre: String,
    val icono: String,
    val color: String
)