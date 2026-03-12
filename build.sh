#!/bin/bash
# Compilar y ejecutar la carrera de caballos
cd "$(dirname "$0")"

echo "📦 Compilando..."
mkdir -p out
javac -d out carrera/*.java

if [ $? -ne 0 ]; then
    echo "❌ Error al compilar"
    exit 1
fi

echo "✅ Compilado correctamente"
echo ""
echo "Para ejecutar:"
echo "  Servidor: java -cp out carrera.Servidor"
echo "  Cliente:  java -cp out carrera.Cliente"
echo ""

# Si se pasa argumento
if [ "$1" == "servidor" ]; then
    java -cp out carrera.Servidor
elif [ "$1" == "cliente" ]; then
    java -cp out carrera.Cliente
else
    echo "Iniciando servidor en segundo plano + 3 clientes de prueba..."
    java -cp out carrera.Servidor &
    sleep 1
    java -cp out carrera.Cliente &
    java -cp out carrera.Cliente &
    java -cp out carrera.Cliente
fi