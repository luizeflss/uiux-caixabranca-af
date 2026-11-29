# Teste de Caixa Branca — Processamento de Pedidos (Cenário 3)

**Aluno:** Luiz Eduardo — Turma AS406TSN2
**Disciplina:** UX/UI e Testes de Software — Prof. Daniel Ohata — Facens
**Cenário atribuído:** 3 — processamento de pedidos (`ProcessadorPedidos`: `calcularAcrescimo(...)` e `processar(...)`)

---

## Sumário

1. [Introdução e identificação do cenário](#1-introdução-e-identificação-do-cenário)
2. [Instruções de execução](#2-instruções-de-execução)
3. [Análise estática](#3-análise-estática)
4. [Grafos de fluxo de controle e convenções](#4-grafos-de-fluxo-de-controle-e-convenções)
5. [Complexidade ciclomática V(G)](#5-complexidade-ciclomática-vg)
6. [Caminhos básicos independentes](#6-caminhos-básicos-independentes)
7. [Matriz de casos de teste e resultados](#7-matriz-de-casos-de-teste-e-resultados)
8. [Correções implementadas e comparação antes/depois](#8-correções-implementadas-e-comparação-antesdepois)
9. [Limitações](#9-limitações)
10. [Conclusão e referências](#10-conclusão-e-referências)

---

## 1. Introdução e identificação do cenário

Este repositório documenta a análise de caixa branca de um código Java legado que processa pedidos de compra. A classe `ProcessadorPedidos` soma os preços dos itens, aplica desconto para clientes VIP e um acréscimo que depende da forma de pagamento. O objetivo é inspecionar o código, modelar o fluxo de controle dos dois métodos principais, calcular a complexidade ciclomática, derivar caminhos básicos, testar e comparar o código original com uma versão revisada.

**Regras de negócio implementadas no original:**

| Regra | Onde |
|---|---|
| PIX: sem acréscimo | `calcularAcrescimo`, L9–L11 |
| Crédito com mais de 1 parcela: acréscimo de 8% | L13–L14 |
| Crédito com 1 parcela (ou menos): acréscimo de 3% | L15–L16 |
| Outra forma de pagamento: sem acréscimo | L19–L20 |
| Preços negativos são ignorados | `processar`, L29 |
| VIP com subtotal acima de 100: desconto de 10%, antes do acréscimo | L33–L34 |
| Pedido aprovado se o total for maior ou igual a zero | L37–L40 |

**Interação entre os métodos:** `processar` chama `calcularAcrescimo` na linha 36, passando o subtotal **já com o desconto VIP**. Por isso, cada caminho de `processar` que chega ao nó 9 percorre também um dos caminhos de `calcularAcrescimo`. Uma exceção lançada em `calcularAcrescimo` (ex.: `pagamento == null`) não é tratada ali: ela sobe até o `catch` de `processar`.

**Estrutura do repositório:**

```
atividade-caixa-branca/                 # raiz deste repositório
├── original/ProcessadorPedidos.java    # código-base sem alterações (referência para grafo e V(G))
├── revisado/ProcessadorPedidos.java    # versão corrigida e comentada
├── testes/
│   ├── TestesProcessadorPedidos.java   # programa de testes repetível (27 casos)
│   ├── executar-testes.sh              # Linux/macOS/Git Bash
│   └── executar-testes.bat             # Windows
├── diagramas/                          # fonte (.dot) e imagens (.png/.svg) dos grafos
├── evidencias/                         # saídas dos testes e capturas
├── PLANO_DE_TESTE.xlsx                 # aba CAIXA BRANCA (ESTÁTICO) preenchida
└── README.md
```

> **Observação sobre a linha 1.** O print do código-base fornecido começa na linha 2 (`public class ProcessadorPedidos {`). A linha 1 não aparece e foi mantida **em branco** em `original/`, para que a numeração de linhas usada neste relatório (L2 a L50) seja a mesma do material da atividade. A classe não usa `package` nem `import`, então isso não altera o comportamento.

---

## 2. Instruções de execução

**Pré-requisito:** JDK 11 ou superior (`java -version` e `javac -version`). Não há dependências externas.

**Windows**, na raiz do repositório:

```bat
testes\executar-testes.bat
```

**Linux, macOS ou Git Bash**, na raiz do repositório:

```bash
bash testes/executar-testes.sh
```

O script compila e executa **o mesmo conjunto de 27 testes duas vezes**: uma contra `original/` e outra contra `revisado/`. A saída aparece no terminal e é gravada em `evidencias/saida-testes-original.txt` e `evidencias/saida-testes-revisado.txt`.

Resultado esperado:

| Versão | Passou | Falhou | Código de saída |
|---|---|---|---|
| original | 11 | 16 | 1 |
| revisado | 27 | 0 | 0 |

As 16 falhas da versão original são **intencionais**: cada uma demonstra um defeito do legado (seção 7). O código de saída do script é o da versão revisada (0 quando todos os testes passam).

Para executar só uma versão manualmente:

```bash
javac -encoding UTF-8 -d build/revisado revisado/ProcessadorPedidos.java testes/TestesProcessadorPedidos.java
java -cp build/revisado TestesProcessadorPedidos revisado
```

---

## 3. Análise estática

A inspeção completa está na planilha **`PLANO_DE_TESTE.xlsx`, aba `CAIXA BRANCA (ESTÁTICO)`**, com 17 itens. Cada item traz o artefato (método/linha), a descrição da ocorrência citando o trecho, a categoria, a severidade com justificativa, o risco e a recomendação. As colunas `ID`, `ITEM`, `STATUS`, `ARTEFATO COM ERRO` e `CORREÇÕES A SEREM REALIZADAS` são as do modelo; as colunas F a J foram acrescentadas para atender aos campos exigidos pela atividade.

**Escala de severidade usada:**

| Severidade | Critério |
|---|---|
| Crítica | Aprova pedido inválido ou causa prejuízo sem nenhum sinal de erro |
| Alta | Resultado errado ou erro escondido em uso plausível |
| Média | Resultado incorreto em condições de borda, ou estrutura que favorece defeitos |
| Baixa | Legibilidade e manutenção, sem impacto funcional |

**Resumo dos achados:**

| # | Ocorrência | Local | Severidade | Teste que comprova |
|---|---|---|---|---|
| 9 | `aprovado` nunca volta a `false`: após um pedido aprovado, um pedido que lança exceção retorna `true` | L4, L39, L44 | **Crítica** | CT19, CT20 |
| 8 | `catch (RuntimeException e) { }` vazio engole qualquer erro | L41–L43 | Alta | CT19, CT20 |
| 5 | `NullPointerException` com `pagamento` nulo (`switch`, L8) e `precos` nulo (`precos.length`, L28) | L8, L28 | Alta | CT07, CT18–CT20 |
| 10 | Preços negativos e `NaN` ignorados em silêncio; `Infinity` aceito; parcelas ≤ 0 aceitas; PIX parcelado aceito; subtotal negativo gera acréscimo negativo | L29, L13, L6 | Alta | CT08, CT09, CT12, CT22, CT23, CT25–CT27 |
| 11 | Forma de pagamento desconhecida cai no `default` com acréscimo zero (`"BOLETO"`, `"credito"`) | L19–L20 | Alta | CT05, CT06, CT21 |
| 7 | Validação, cálculo e estado na mesma classe; resultado depende de chamadas anteriores | L2–L50 | Média | CT19 |
| 12 | Pedido vazio é aprovado com total 0; limite do VIP (`> 100`) não documentado | L28, L33 | Média | CT11, CT14 |
| 14 | `double` para dinheiro: `0.1 + 0.2 = 0.30000000000000004` | L3, L26, L36 | Média | CT24 |
| 15 | `processar` só devolve boolean, sem motivo; após uma falha não há como saber que `getUltimoTotal` se refere a outro pedido | L44, L47 | Média | CT19 |
| 13 | `if (total >= 0)` é sempre verdadeiro (código morto); `acrescimo = 0` repetido | L37, L10, L20 | Baixa | caminho P5 (inviável) |
| 1, 3 | Sem Javadoc; números mágicos (0.08, 0.03, 0.90, 100) | todo o código | Baixa | — |
| 17 | Estado mutável sem sincronização | L3–L4 | Baixa | — |
| 2, 4, 6, 16 | Nomes de classe e métodos claros, laço com parada, variáveis inicializadas, sem recursos externos | — | Conforme / N/A | — |

**Por que o item 9 é crítico.** Os dois defeitos de maior risco se somam. Veja o cenário de CT19:

```java
ProcessadorPedidos p = new ProcessadorPedidos();
p.processar(new double[]{50, 30}, "PIX", false, 1);   // aprovado = true, ultimoTotal = 80.0
p.processar(null, "PIX", false, 1);                    // NPE em precos.length → catch vazio → return aprovado
// retorna TRUE e getUltimoTotal() continua 80.0
```

O pedido inválido é "aprovado" com o valor do pedido anterior, e nada no retorno indica o erro.

**Por que `if (total >= 0)` é código morto.** Só entram no subtotal valores que passaram em `precos[i] >= 0`. `NaN` não passa nesse teste e o `-Infinity` também não, então o subtotal nunca é negativo nem `NaN`. O desconto multiplica por 0,90 (positivo) e o acréscimo é `0` ou `subtotal × taxa positiva`. Logo `total >= 0` é sempre verdadeiro (inclusive para `+Infinity`) e o ramo falso nunca executa.

---

## 4. Grafos de fluxo de controle e convenções

Os grafos foram desenhados sobre o **código original** (regra 3.1). Fontes em Graphviz (`diagramas/*.dot`) e imagens em `diagramas/*.png` e `*.svg`. Para regenerar: `dot -Tpng diagramas/grafo-processar.dot -o diagramas/grafo-processar.png`.

### Convenções aplicadas

| Elemento | Convenção |
|---|---|
| Entrada e saída | Um nó de entrada (primeiro comando) e um nó de saída (o `return`), ambos em verde. Cada método tem um único `return`. |
| Comandos sequenciais | Comandos em sequência sem desvio ficam no mesmo nó (ex.: L38–L39 no nó 11). |
| `if` | Nó de decisão (losango) com duas arestas: V e F. |
| `for` | Três nós: inicialização (`int i = 0`), condição (`i < precos.length`, decisão) e incremento (`i++`). A aresta F da condição representa o **término do laço**. |
| `switch` | Um nó de decisão com **uma aresta por `case` e uma para o `default`** (3 saídas). Na contagem por decisões, um `switch` com *k* saídas vale *k − 1*. |
| `break` | Modelado como nó próprio, com aresta para o fim do `switch` (o `return`), mostrando que não há *fall-through*. |
| `return` | Nó de saída; as arestas que chegam a ele contam na topologia. |
| Condição composta | `vip && subtotal > 100` é tratada como **uma** decisão (um nó). Os dois operandos são cobertos nos testes CT13, CT14 e CT15 (cobertura de condição). Se cada operando virasse um nó, `processar` teria V(G) = 8. |
| `try/catch` | O `catch` é um nó próprio (em vermelho). As **arestas excepcionais** (em vermelho, rótulo `x`) saem do nó onde a exceção pode ocorrer e entram no nó do `catch`. |
| Chamada de método | `calcularAcrescimo` aparece como um nó de `processar` (nó 9). Seu fluxo interno está no próprio grafo. |

### Exceções modeladas e excluídas

| Aresta | De → Para | Exceção | Condição |
|---|---|---|---|
| x1 | `processar` nó 3 → nó 12 | `NullPointerException` | `precos == null` ao avaliar `precos.length` |
| x2 | `processar` nó 9 → nó 12 | `NullPointerException` | `pagamento == null`: o `switch` (L8) lança, a exceção sobe de `calcularAcrescimo` e é capturada em `processar` |

**Não modeladas, com motivo:**

- `ArrayIndexOutOfBoundsException` em `precos[i]` (L29–L30): impossível, pois o índice é limitado por `i < precos.length`.
- `ArithmeticException`: operações com `double` não lançam (resultam em `Infinity` ou `NaN`).
- `Error` (ex.: `OutOfMemoryError`): não é `RuntimeException`, não é capturado pelo `catch` e não depende da lógica do método.
- **Em `calcularAcrescimo`**, a NPE do nó 2 não vira aresta, porque o método não tem `try/catch`: a exceção **sai do método**. Representá-la exigiria um segundo nó de saída, quebrando a convenção de saída única. Ela é modelada onde é tratada (aresta x2 de `processar`) e testada diretamente no CT07.

### Grafo 1 — `calcularAcrescimo(String pagamento, double subtotal, int parcelas)`

![Grafo de calcularAcrescimo](diagramas/grafo-calcularAcrescimo.png)

| Nó | Linha(s) | Conteúdo |
|---|---|---|
| 1 | L6–L7 | Entrada; `double acrescimo = 0` |
| 2 | L8 | `switch (pagamento)` — decisão (3 saídas) |
| 3 | L9–L10 | `case "PIX": acrescimo = 0` |
| 4 | L11 | `break` |
| 5 | L12–L13 | `case "CREDITO": if (parcelas > 1)` — decisão |
| 6 | L14 | `acrescimo = subtotal * 0.08` |
| 7 | L16 | `acrescimo = subtotal * 0.03` |
| 8 | L18 | `break` |
| 9 | L19–L20 | `default: acrescimo = 0` |
| 10 | L22 | `return acrescimo` — saída |

**Arestas (12):** e1 (1→2), e2 (2→3, "PIX"), e3 (2→5, "CREDITO"), e4 (2→9, default), e5 (3→4), e6 (4→10), e7 (5→6, V), e8 (5→7, F), e9 (6→8), e10 (7→8), e11 (8→10), e12 (9→10).

### Grafo 2 — `processar(double[] precos, String pagamento, boolean vip, int parcelas)`

![Grafo de processar](diagramas/grafo-processar.png)

| Nó | Linha(s) | Conteúdo |
|---|---|---|
| 1 | L25–L26 | Entrada; `double subtotal = 0` |
| 2 | L27–L28 | `try {` e `int i = 0` |
| 3 | L28 | `i < precos.length` — decisão do laço |
| 4 | L29 | `if (precos[i] >= 0)` — decisão |
| 5 | L30 | `subtotal += precos[i]` |
| 6 | L28 | `i++` |
| 7 | L33 | `if (vip && subtotal > 100)` — decisão |
| 8 | L34 | `subtotal = subtotal * 0.90` |
| 9 | L36 | `total = subtotal + calcularAcrescimo(...)` — chamada |
| 10 | L37 | `if (total >= 0)` — decisão |
| 11 | L38–L39 | `ultimoTotal = total; aprovado = true` |
| 12 | L41–L43 | `catch (RuntimeException e) { }` |
| 13 | L44 | `return aprovado` — saída |

**Arestas normais (16):** e1 (1→2), e2 (2→3), e3 (3→4, V), e4 (3→7, F = fim do laço), e5 (4→5, V), e6 (4→6, F), e7 (5→6), e8 (6→3, volta do laço), e9 (7→8, V), e10 (7→9, F), e11 (8→9), e12 (9→10), e13 (10→11, V), e14 (10→13, F — inalcançável), e15 (11→13), e16 (12→13).
**Arestas excepcionais (2):** x1 (3→12), x2 (9→12).

---

## 5. Complexidade ciclomática V(G)

Fórmula: **V(G) = E − N + 2P**, com P = 1 (cada método é um único componente conectado).

| Método | N (nós) | E (arestas) | P | V(G) = E − N + 2P |
|---|---|---|---|---|
| `calcularAcrescimo` | 10 | 12 | 1 | 12 − 10 + 2 = **4** |
| `processar` | 13 | 18 (16 + 2 excepcionais) | 1 | 18 − 13 + 2 = **7** |

### Verificação 1 — contagem de decisões (V(G) = decisões + 1)

**`calcularAcrescimo`:**

| Nó | Decisão | Saídas | Contribuição |
|---|---|---|---|
| 2 | `switch` (PIX / CREDITO / default) | 3 | 3 − 1 = 2 |
| 5 | `if (parcelas > 1)` | 2 | 1 |
| | **Total** | | **3 → V(G) = 3 + 1 = 4** ✔ |

**`processar`:**

| Nó | Decisão | Saídas | Contribuição |
|---|---|---|---|
| 3 | `i < precos.length` + exceção x1 | 3 (V, F, x1) | 2 |
| 4 | `if (precos[i] >= 0)` | 2 | 1 |
| 7 | `if (vip && subtotal > 100)` | 2 | 1 |
| 9 | chamada + exceção x2 | 2 (normal, x2) | 1 |
| 10 | `if (total >= 0)` | 2 | 1 |
| | **Total** | | **6 → V(G) = 6 + 1 = 7** ✔ |

Sem as duas arestas excepcionais (e sem o nó 12 do `catch` e sua aresta e16, que ficariam inalcançáveis), `processar` teria 4 decisões, N = 12, E = 15 e V(G) = 15 − 12 + 2 = **5**. Cada aresta excepcional acrescenta um caminho independente, o que reflete o comportamento real: o `catch` é um destino alternativo de execução.

### Verificação 2 — regiões (grafo planar: V(G) = número de regiões)

- **`calcularAcrescimo`: 4 regiões.** (R1) entre os ramos PIX e CREDITO; (R2) entre os ramos V e F do `if (parcelas > 1)`; (R3) entre o ramo CREDITO e o `default`; (R4) região externa.
- **`processar`: 7 regiões.** (R1) dentro do laço, entre e5–e7 e e6; (R2) ciclo do laço 3→4→6→3; (R3) entre e9–e11 e e10 (desconto VIP); (R4) entre e13–e15 e e14 (`total >= 0`); (R5) entre o fluxo normal 9→10→13 e a aresta x2 com e16; (R6) delimitada pela aresta x1 (3→12) e pelo caminho 3→7→9→12 (e4, e10, x2); (R7) região externa.

Os três métodos de cálculo concordam: **V(G) = 4** para `calcularAcrescimo` e **V(G) = 7** para `processar`.

---

## 6. Caminhos básicos independentes

O conjunto abaixo tem exatamente V(G) caminhos por método. Cada caminho acrescenta ao menos uma aresta que os anteriores não usavam, o que garante a independência linear. **Não** se trata de todos os caminhos possíveis: o laço gera infinitos caminhos (uma volta, duas voltas…), e a base usa no máximo as voltas necessárias para cobrir cada aresta.

### `calcularAcrescimo` — V(G) = 4

| Caminho | Nós | Aresta nova | Condição de execução | Testes |
|---|---|---|---|---|
| A1 | 1 → 2 → 3 → 4 → 10 | (base) | `"PIX".equals(pagamento)` | CT01 |
| A2 | 1 → 2 → 5 → 6 → 8 → 10 | e3, e7, e9, e11 | `"CREDITO".equals(pagamento)` e `parcelas > 1` | CT02, CT04 |
| A3 | 1 → 2 → 5 → 7 → 8 → 10 | e8, e10 | `"CREDITO".equals(pagamento)` e `parcelas <= 1` | CT03, CT08, CT09 |
| A4 | 1 → 2 → 9 → 10 | e4, e12 | `pagamento` não nulo, diferente de "PIX" e "CREDITO" | CT05, CT06 |

Fora da base (exceção): `pagamento == null` interrompe no nó 2 com `NullPointerException` — CT07.

### `processar` — V(G) = 7

| Caminho | Nós | Aresta nova | Condição de execução | Testes |
|---|---|---|---|---|
| P1 | 1 → 2 → 3 → 7 → 9 → 10 → 11 → 13 | (base) | `precos.length == 0` (laço não executa); `pagamento` não nulo | CT11 |
| P2 | 1 → 2 → 3 → **4 → 5 → 6 → 3** → 7 → 9 → 10 → 11 → 13 | e3, e5, e7, e8 | `precos.length == 1` e `precos[0] >= 0`; sem desconto (`vip == false` ou subtotal `<= 100`); `pagamento` não nulo | CT14, CT15, CT17, CT21, CT23, CT25, CT26 · com 2 itens: CT10, CT24 |
| P3 | 1 → 2 → 3 → 4 → **6** → 3 → 7 → 9 → 10 → 11 → 13 | e6 | `precos.length == 1` e `precos[0]` negativo ou `NaN` (ignorado); `pagamento` não nulo | CT27 · com 2 itens: CT12, CT22 |
| P4 | 1 → 2 → 3 → 4 → 5 → 6 → 3 → 7 → **8** → 9 → 10 → 11 → 13 | e9, e11 | `precos.length == 1`, `precos[0] > 100`, `vip == true`; `pagamento` não nulo | com 2 itens: CT13, CT16 |
| P5 | 1 → 2 → 3 → 4 → 5 → 6 → 3 → 7 → 9 → 10 → **13** | e14 | `total < 0` — **INVIÁVEL** (seção 3) | — |
| P6 | 1 → 2 → 3 → **12** → 13 | x1, e16 | `precos == null` | CT18, CT19 |
| P7 | 1 → 2 → 3 → 4 → 5 → 6 → 3 → 7 → 9 → **12** → 13 | x2 | `precos.length == 1`, `precos[0] >= 0`, sem desconto, `pagamento == null` | CT20 |

**Iterações.** As condições acima descrevem a execução exata de cada caminho, com 0 (P1) ou 1 volta no laço (P2–P5, P7). Os testes marcados "com 2 itens" percorrem a mesma sequência com uma volta extra do ciclo 3→4→(5)→6→3: não usam nenhuma aresta fora do caminho, exceto CT12 e CT22, que combinam uma volta de P3 com uma de P2 (arestas e5 e e7). P4 foi exercitado com 2 itens (CT13 e CT16); com um único item acima de 100 a execução seria exatamente a sequência descrita.

**Caminho inviável.** P5 faz parte da base matemática, mas nenhuma entrada o executa. Isso não é falha do método de caminhos básicos: é a evidência de que a condição `total >= 0` é código morto, e por isso foi removida na versão revisada.

**Interação entre os métodos.** No nó 9, cada caminho de `processar` passa por um caminho de `calcularAcrescimo`. Os testes combinam os dois de forma explícita (ex.: P4 + A2 em CT16, P2 + A3 em CT17, P2 + A4 em CT21). P7 é justamente a interação problemática: uma exceção de `calcularAcrescimo` (nó 2) desvia `processar` para o `catch`.

---

## 7. Matriz de casos de teste e resultados

O programa `testes/TestesProcessadorPedidos.java` implementa os casos abaixo. O mesmo programa roda contra as duas versões; as colunas de resultado vêm das saídas em `evidencias/`.

**Critério do resultado esperado.** Para os caminhos normais, vale a regra de negócio do original (taxas e desconto). Para entradas inválidas, o esperado é o comportamento correto de um processador de pedidos: **rejeitar com sinal claro** (exceção documentada em `calcularAcrescimo`, `false` em `processar`), e nunca aprovar nem calcular em silêncio.

| ID | Método | Caminho(s) | Entrada | Pré-condição | Resultado esperado | Observado — original | Situação — original | Observado — revisado | Situação — revisado | Evidência |
|---|---|---|---|---|---|---|---|---|---|---|
| CT01 | calcularAcrescimo | A1 | `"PIX", 100.0, 1` | - | 0.0 | retornou 0.0 | **PASSOU** | retornou 0.0 | **PASSOU** | E1, E2 · CT01 |
| CT02 | calcularAcrescimo | A2 | `"CREDITO", 100.0, 3` | - | 8.0 (8%) | retornou 8.0 | **PASSOU** | retornou 8.0 | **PASSOU** | E1, E2 · CT02 |
| CT03 | calcularAcrescimo | A3 | `"CREDITO", 100.0, 1` | - | 3.0 (3%) | retornou 3.0 | **PASSOU** | retornou 3.0 | **PASSOU** | E1, E2 · CT03 |
| CT04 | calcularAcrescimo | A2 (limite) | `"CREDITO", 100.0, 2` | - | 8.0 (2 é o menor parcelamento) | retornou 8.0 | **PASSOU** | retornou 8.0 | **PASSOU** | E1, E2 · CT04 |
| CT05 | calcularAcrescimo | A4 | `"BOLETO", 100.0, 1` | - | IllegalArgumentException | retornou 0.0 (entrada inválida aceita) | **FALHOU** | IllegalArgumentException: Forma de pagamento inválida: BOLETO | **PASSOU** | E1, E2 · CT05 |
| CT06 | calcularAcrescimo | A4 | `"credito", 100.0, 3` | - | 8.0 (crédito em minúsculas) | retornou 0.0 | **FALHOU** | retornou 8.0 | **PASSOU** | E1, E2 · CT06 |
| CT07 | calcularAcrescimo | nó 2 (exceção) | `null, 100.0, 1` | - | IllegalArgumentException | NullPointerException não documentada | **FALHOU** | IllegalArgumentException: Forma de pagamento inválida: null | **PASSOU** | E1, E2 · CT07 |
| CT08 | calcularAcrescimo | A3 | `"CREDITO", 100.0, 0` | - | IllegalArgumentException | retornou 3.0 (entrada inválida aceita) | **FALHOU** | IllegalArgumentException: Número de parcelas deve ser no mínimo 1: 0 | **PASSOU** | E1, E2 · CT08 |
| CT09 | calcularAcrescimo | A3 | `"CREDITO", -100.0, 1` | - | IllegalArgumentException | retornou -3.0 (entrada inválida aceita) | **FALHOU** | IllegalArgumentException: Subtotal inválido: -100.0 | **PASSOU** | E1, E2 · CT09 |
| CT10 | processar | P2 + A1 | `{50, 30}, "PIX", false, 1` | instância nova | aprovado, total 80.0 | aprovado=true, total=80.0 | **PASSOU** | aprovado=true, total=80.0 | **PASSOU** | E1, E2 · CT10 |
| CT11 | processar | P1 + A1 | `{}, "PIX", false, 1` | instância nova | rejeitado (pedido sem itens) | aprovado=true, total=0.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT11 |
| CT12 | processar | P3 + A1 | `{50, -10}, "PIX", false, 1` | instância nova | rejeitado (preço negativo) | aprovado=true, total=50.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT12 |
| CT13 | processar | P4 + A1 | `{80, 40}, "PIX", true, 1` | instância nova | aprovado, total 108.0 (120 - 10%) | aprovado=true, total=108.0 | **PASSOU** | aprovado=true, total=108.0 | **PASSOU** | E1, E2 · CT13 |
| CT14 | processar | P2 (limite VIP) | `{100}, "PIX", true, 1` | instância nova | aprovado, total 100.0 (sem desconto) | aprovado=true, total=100.0 | **PASSOU** | aprovado=true, total=100.0 | **PASSOU** | E1, E2 · CT14 |
| CT15 | processar | P2 (vip=false) | `{150}, "PIX", false, 1` | instância nova | aprovado, total 150.0 (sem desconto) | aprovado=true, total=150.0 | **PASSOU** | aprovado=true, total=150.0 | **PASSOU** | E1, E2 · CT15 |
| CT16 | processar | P4 + A2 | `{80, 40}, "CREDITO", true, 3` | instância nova | aprovado, total 116.64 (108 + 8%) | aprovado=true, total=116.64 | **PASSOU** | aprovado=true, total=116.64 | **PASSOU** | E1, E2 · CT16 |
| CT17 | processar | P2 + A3 | `{50}, "CREDITO", false, 1` | instância nova | aprovado, total 51.5 (50 + 3%) | aprovado=true, total=51.5 | **PASSOU** | aprovado=true, total=51.5 | **PASSOU** | E1, E2 · CT17 |
| CT18 | processar | P6 | `null, "PIX", false, 1` | instância nova | rejeitado | aprovado=false, total=0.0 | **PASSOU** ¹ | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT18 |
| CT19 | processar | P6 | `null, "PIX", false, 1` | pedido de 80.0 aprovado antes | rejeitado; total segue 80.0 | aprovado=true, total=80.0 | **FALHOU** | aprovado=false, total=80.0 | **PASSOU** | E1, E2 · CT19 |
| CT20 | processar | P7 | `{20}, null, false, 1` | pedido de 80.0 aprovado antes | rejeitado; total segue 80.0 | aprovado=true, total=80.0 | **FALHOU** | aprovado=false, total=80.0 | **PASSOU** | E1, E2 · CT20 |
| CT21 | processar | P2 + A4 | `{100}, "BOLETO", false, 1` | instância nova | rejeitado (forma inválida) | aprovado=true, total=100.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT21 |
| CT22 | processar | P3 + A1 | `{NaN, 50}, "PIX", false, 1` | instância nova | rejeitado (preço NaN) | aprovado=true, total=50.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT22 |
| CT23 | processar | P2 + A1 | `{+Infinity}, "PIX", false, 1` | instância nova | rejeitado (preço infinito) | aprovado=true, total=Infinity | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT23 |
| CT24 | processar | P2 + A1 | `{0.1, 0.2}, "PIX", false, 1` | instância nova | aprovado, total exatamente 0.3 | aprovado=true, total=0.30000000000000004 | **FALHOU** | aprovado=true, total=0.3 | **PASSOU** | E1, E2 · CT24 |
| CT25 | processar | P2 + A3 | `{100}, "CREDITO", false, 0` | instância nova | rejeitado (parcelas < 1) | aprovado=true, total=103.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT25 |
| CT26 | processar | P2 + A1 | `{100}, "PIX", false, 3` | instância nova | rejeitado (PIX parcelado) | aprovado=true, total=100.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT26 |
| CT27 | processar | P3 + A1 | `{-10}, "PIX", false, 1` | instância nova | rejeitado (único preço negativo) | aprovado=true, total=0.0 | **FALHOU** | aprovado=false, total=0.0 | **PASSOU** | E1, E2 · CT27 |

¹ CT18 passa no original **por acaso**: a NPE é engolida e `aprovado` ainda tem o valor inicial `false`. O mesmo cenário com uma aprovação anterior (CT19) mostra que o comportamento é incorreto.

**Totais:** original 11 passaram e 16 falharam; revisado 27 passaram.

**Evidência:** E1 = `evidencias/saida-testes-original.txt` e `evidencias/print-execucao-original.png`; E2 = `evidencias/saida-testes-revisado.txt` e `evidencias/print-execucao-revisado.png`. Em cada arquivo, a linha do caso tem o mesmo ID da matriz. Para reproduzir, execute o script da seção 2.

**Classificação dos casos:** normais (CT01–CT03, CT06 — forma em minúsculas, CT10, CT13, CT15 — cobertura da condição `vip`, CT16, CT17); limites (CT04 — menor parcelamento, CT11 — pedido vazio, CT14 — subtotal exatamente 100); precisão (CT24); erros e exceções (CT07, CT18–CT20); entradas inválidas (CT05, CT08, CT09, CT12, CT21–CT23, CT25–CT27).

**Cobertura dos caminhos básicos:** A1–A4 e P1–P4, P6, P7 executados. P5 é inviável. Todas as arestas viáveis dos dois grafos foram percorridas; a única aresta não coberta é e14, que é inalcançável.

### Evidências

- `evidencias/saida-testes-original.txt` — saída completa da execução contra o original.
- `evidencias/saida-testes-revisado.txt` — saída completa da execução contra o revisado.
- `evidencias/print-execucao-original.png` e `evidencias/print-execucao-revisado.png` — capturas do terminal.

Trecho da saída (original):

```text
CT19  processar          P6               FALHOU   rejeitado; total segue 80.0  →  aprovado=true, total=80.0
CT20  processar          P7               FALHOU   rejeitado; total segue 80.0  →  aprovado=true, total=80.0
CT24  processar          P2 + A1          FALHOU   aprovado, total exatamente 0.3  →  aprovado=true, total=0.30000000000000004
Total: 27 · passou: 11 · falhou: 16
```

Trecho da saída (revisado):

```text
CT19  processar          P6               PASSOU   rejeitado; total segue 80.0  →  aprovado=false, total=80.0
CT20  processar          P7               PASSOU   rejeitado; total segue 80.0  →  aprovado=false, total=80.0
CT24  processar          P2 + A1          PASSOU   aprovado, total exatamente 0.3  →  aprovado=true, total=0.3
Total: 27 · passou: 27 · falhou: 0
```

### Caminhos difíceis de induzir e test doubles (item 2.6)

| Situação | Dificuldade | Estratégia |
|---|---|---|
| P5 (`total < 0`) | Inviável: nenhuma entrada produz total negativo | Não há entrada possível. Só seria executado alterando o código (ex.: um *stub* de `calcularAcrescimo` que devolva valor negativo). A conclusão correta é remover a condição, como foi feito. |
| x2 com **outras** exceções além da NPE | `calcularAcrescimo` só lança NPE com as entradas atuais; uma falha inesperada (ex.: `IllegalStateException`) não pode ser provocada por parâmetros | **Stub por subclasse**: `new ProcessadorPedidos() { @Override public double calcularAcrescimo(...) { throw new IllegalStateException(); } }`. Permite verificar o que `processar` faz com qualquer `RuntimeException`. |
| Verificar a **interação** (o subtotal que `processar` envia a `calcularAcrescimo`) | O valor intermediário não é observável pelo retorno | **Spy** (Mockito `spy` + `verify(p).calcularAcrescimo("CREDITO", 108.0, 3)`), ou uma subclasse que registra os argumentos. Confirma que o desconto VIP é aplicado antes do acréscimo. |
| Uso concorrente da mesma instância | Depende de escalonamento de threads; não é determinístico | Teste de estresse com `ExecutorService` e várias threads na mesma instância, repetido muitas vezes; ou revisão de código. Na versão revisada, documentado que cada thread usa sua própria instância. |

Nenhum caminho depende de recurso externo (banco, arquivo, rede), então não foi necessário simular infraestrutura.

---

## 8. Correções implementadas e comparação antes/depois

`original/` permanece intacto. As mudanças em `revisado/ProcessadorPedidos.java` estão marcadas no código com `[REV-n]`.

| Marca | Correção | Problema resolvido (item da planilha) | Testes que comprovam |
|---|---|---|---|
| REV-1 | `aprovado = false` no início de cada `processar`; só vira `true` após todas as validações | Estado herdado entre chamadas (9 — Crítica) | CT19, CT20 |
| REV-2 | `try/catch` vazio removido. Entradas inválidas são detectadas antes do cálculo; o motivo fica em `getMotivoRejeicao()` e o status em `isAprovado()`; o Javadoc de `getUltimoTotal()` informa que o valor é o do último pedido aprovado | Exceções engolidas (8); retorno sem motivo (15) | CT18–CT20 |
| REV-3 | Validação de entrada: `precos` não nulo e não vazio; cada preço finito e `>= 0`; parcelas `>= 1`; subtotal válido em `calcularAcrescimo` | Validação (5, 10, 12) | CT07–CT09, CT11, CT12, CT22, CT23, CT25, CT27 |
| REV-4 | Enum `FormaPagamento` com busca sem diferenciar maiúsculas; forma desconhecida é rejeitada; o `default` do `switch` lança `IllegalStateException` (só alcançável se um novo valor do enum ficar sem regra) | Forma desconhecida cobrada com zero (11) | CT05, CT06, CT21 |
| REV-5 | PIX só aceita 1 parcela | Parcelamento impossível aceito (10) | CT26 (regra assumida, ver Limitações) |
| REV-6 | `BigDecimal` com 2 casas e `HALF_UP`; constantes nomeadas para taxas, fator e limite; Javadoc | `double` para dinheiro (14); números mágicos (3); documentação (1) | CT24 |
| REV-7 | `if (total >= 0)` removido | Código morto (13) | caminho P5 |

**A API pública foi mantida** (`calcularAcrescimo`, `processar`, `getUltimoTotal`, com as mesmas assinaturas). Isso permite rodar o mesmo conjunto de testes nas duas versões. Foram acrescentados `isAprovado()` e `getMotivoRejeicao()`.

### Comparação

| Aspecto | Original | Revisado |
|---|---|---|
| **Segurança / integridade** | Pedido inválido pode ser aprovado com o total do anterior; forma inválida evita o acréscimo | Pedido inválido sempre rejeitado; só formas conhecidas são aceitas |
| **Confiabilidade** | Resultado depende do histórico da instância; `double` gera diferenças de centavos | Cada chamada é independente; valores exatos em 2 casas |
| **Tratamento de erros** | `catch (RuntimeException)` vazio; NPE sem mensagem em `calcularAcrescimo` | Sem captura genérica; `IllegalArgumentException` com mensagem em `calcularAcrescimo`; motivo registrado em `processar` |
| **Legibilidade** | Sem documentação; números mágicos; Strings literais | Javadoc com as regras; constantes; enum; métodos auxiliares com uma responsabilidade cada |
| **Testes** | 11 de 27 | 27 de 27 |

### Mudança de complexidade ciclomática

Contagem por decisões (+1) no código revisado, com a mesma convenção (condição composta = uma decisão):

| Método (revisado) | Decisões | V(G) |
|---|---|---|
| `processar` | `if (motivoRejeicao != null)`, `if (vip && …)` | **3** (era 7) |
| `calcularAcrescimo` (público) | 3 `if` de validação | 4 |
| `calcularAcrescimo` (privado, regra) | `switch` de 3 saídas (2) + ternário (1) | 4 |
| `validarPedido` | 2 `if` + `for` + `if` no laço + `if` da forma | 6 |
| `validarParcelas` | 2 `if` | 3 |
| `FormaPagamento.buscar` | `if` + `for` + `if` | 4 |
| `somarPrecos` | `for` | 2 |
| `valorMonetarioValido` | nenhum comando de decisão (uma única expressão booleana) | 1 |

Como nos grafos do original, condições compostas com `&&` (em `processar`, `validarParcelas` e `valorMonetarioValido`) contam como uma decisão.

`processar` caiu de 7 para 3. Comparando nas mesmas condições, sem as 2 arestas excepcionais (que deixaram de existir junto com o `try/catch`), a queda é de 5 para 3: a validação saiu para métodos próprios e o teste `total >= 0`, que era código morto, foi removido. A complexidade **total** da classe aumentou, porque a versão revisada verifica muito mais situações. Isso é esperado e desejável: a atividade lembra que é possível melhorar o código sem reduzir V(G). O que diminuiu foi a complexidade de cada unidade, que ficou pequena, nomeada e testável em separado.

---

## 9. Limitações

1. **Linha 1 do original.** Não aparece no print fornecido; foi mantida em branco (seção 1).
2. **Testes sem framework.** Optou-se por um programa de testes próprio, sem JUnit, para que a execução dependa só do JDK. Ele é repetível e tem código de saída, mas não gera relatório de cobertura. A cobertura de caminhos e arestas foi verificada **manualmente** pela matriz da seção 7 (sem ferramenta como JaCoCo).
3. **Regras assumidas na versão revisada.** Não há especificação formal; estas decisões foram tomadas e estão documentadas no código:
   - forma de pagamento aceita sem diferenciar maiúsculas (`"credito"` = `"CREDITO"`);
   - PIX com mais de 1 parcela é rejeitado;
   - preço igual a 0 é aceito (ex.: brinde);
   - cada preço é arredondado para 2 casas antes da soma;
   - `getUltimoTotal()` mantém o total do último pedido **aprovado** (não é zerado quando um pedido é rejeitado);
   - o limite do desconto VIP continua `> 100` (100 exatos não recebem desconto), como no original.
4. **Concorrência.** Não foi corrigida; foi documentada (cada thread deve usar sua própria instância). O teste de estresse da seção 7 não foi implementado.
5. **Test doubles.** As estratégias com *stub* e *spy* foram descritas, mas não implementadas, para manter o projeto sem dependências.
6. **Ambiente das evidências.** As saídas (`.txt`) e as capturas (`.png`) em `evidencias/` foram geradas na mesma sessão, em Linux com OpenJDK 21: os `.txt` pelo script da seção 2 e as capturas executando os mesmos comandos de compilação e execução diretamente no terminal (por isso o horário registrado difere em alguns segundos). Cada saída registra data, versão do Java e sistema operacional. Os scripts reproduzem o mesmo resultado em qualquer máquina com JDK 11 ou superior.

---

## 10. Conclusão e referências

A análise mostrou que o código original funciona nos caminhos felizes (passou em 11 de 27 testes: 10 com entradas válidas e o CT18, que passa por acaso), mas falha em quase todas as situações de erro. O problema mais grave é a combinação de dois defeitos: o atributo `aprovado`, que nunca volta a `false`, e o `catch` vazio. Juntos, fazem um pedido inválido ser aprovado com o total do pedido anterior, sem nenhum sinal de erro.

A modelagem do fluxo de controle foi útil além do cálculo de V(G). Ao derivar os caminhos básicos de `processar`, o caminho P5 se mostrou inviável, o que provou que `if (total >= 0)` é código morto. As arestas excepcionais x1 e x2 apontaram exatamente onde testar a falha de estado. Assim, cada um dos 7 caminhos independentes virou ao menos um caso de teste, e as falhas encontradas nos testes coincidem com os itens de severidade alta e crítica da análise estática.

A versão revisada corrige todos os itens de severidade crítica e alta e os de severidade média, com exceção do item 7 (arquitetura), que foi tratado só em parte: a validação e o cálculo foram separados em métodos, mas o estado da instância continua existindo e está documentado. Ela mantém a mesma API e passa nos 27 testes. A complexidade de `processar` caiu de 7 para 3 (de 5 para 3, sem contar as arestas excepcionais), mas a da classe como um todo aumentou, porque ela agora valida o que antes ignorava. Isso mostra que reduzir V(G) não é o objetivo em si: o objetivo é que cada decisão seja explícita, nomeada e testada.

### Referências

- McCABE, T. J. A Complexity Measure. *IEEE Transactions on Software Engineering*, v. SE-2, n. 4, p. 308–320, 1976.
- MYERS, G. J.; SANDLER, C.; BADGETT, T. *The Art of Software Testing*. 3. ed. Hoboken: Wiley, 2011.
- PRESSMAN, R. S.; MAXIM, B. R. *Engenharia de Software: uma abordagem profissional*. 8. ed. Porto Alegre: AMGH, 2016.
- MITRE. *Common Weakness Enumeration*: CWE-20 (Improper Input Validation), CWE-390 (Detection of Error Condition Without Action), CWE-396 (Declaration of Catch for Generic Exception), CWE-476 (NULL Pointer Dereference), CWE-561 (Dead Code), CWE-1069 (Empty Exception Block), CWE-1339 (Insufficient Precision or Accuracy of a Real Number). Disponível em: https://cwe.mitre.org.
- ORACLE. *Java SE Documentation — java.math.BigDecimal*. Disponível em: https://docs.oracle.com/en/java/javase/.
- OHATA, D. Materiais de aula da disciplina UX/UI e Testes de Software. Sorocaba: Facens, 2026.
