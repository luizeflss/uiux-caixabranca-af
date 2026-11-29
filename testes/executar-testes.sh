#!/usr/bin/env bash
# Compila e executa o mesmo conjunto de testes contra as versoes original e revisada.
# Uso (na raiz do repositorio):  bash testes/executar-testes.sh
# As saidas tambem sao gravadas em evidencias/.
# Codigo de saida do script: o da versao revisada (0 = todos os testes passaram).
# As falhas da versao original sao esperadas: demonstram os defeitos do legado.
set -u
cd "$(dirname "$0")/.."
mkdir -p build evidencias
codigo_revisado=1

for versao in original revisado; do
  rm -rf "build/$versao" && mkdir -p "build/$versao"
  javac -encoding UTF-8 -d "build/$versao" "$versao/ProcessadorPedidos.java" testes/TestesProcessadorPedidos.java || exit 2
  java -Dfile.encoding=UTF-8 -Dstdout.encoding=UTF-8 -cp "build/$versao" TestesProcessadorPedidos "$versao" > "evidencias/saida-testes-$versao.txt"
  codigo=$?
  echo "Código de saída ($versao): $codigo" >> "evidencias/saida-testes-$versao.txt"
  cat "evidencias/saida-testes-$versao.txt"
  echo
  [ "$versao" = revisado ] && codigo_revisado=$codigo
done
exit "$codigo_revisado"
