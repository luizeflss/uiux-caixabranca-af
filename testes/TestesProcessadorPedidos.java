import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Programa de testes repetível para a classe ProcessadorPedidos.
 *
 * <p>O mesmo conjunto de casos roda contra a versão original e contra a
 * revisada (veja executar-testes.sh / executar-testes.bat). Os casos usam
 * apenas a API pública comum às duas versões: calcularAcrescimo, processar
 * e getUltimoTotal.</p>
 *
 * <p>Não depende de bibliotecas externas: basta um JDK 11 ou superior.
 * O código de saída é 0 quando todos os casos passam e 1 quando algum falha.</p>
 */
public class TestesProcessadorPedidos {

    private static final double DELTA = 1e-9;

    /** Um caso da matriz de testes do README. */
    private static final class Caso {
        final String id, metodo, caminho, entrada, preCondicao, esperado;
        final Execucao execucao;

        Caso(String id, String metodo, String caminho, String entrada, String preCondicao,
             String esperado, Execucao execucao) {
            this.id = id; this.metodo = metodo; this.caminho = caminho; this.entrada = entrada;
            this.preCondicao = preCondicao; this.esperado = esperado; this.execucao = execucao;
        }
    }

    /** Executa o caso e devolve o resultado observado. */
    private interface Execucao {
        Resultado executar() throws Exception;
    }

    private static final class Resultado {
        final boolean passou;
        final String observado;

        Resultado(boolean passou, String observado) {
            this.passou = passou; this.observado = observado;
        }
    }

    // ----------------------------------------------------------- verificações

    private static Resultado acrescimoIgual(String pagamento, double subtotal, int parcelas, double esperado) {
        double obtido = new ProcessadorPedidos().calcularAcrescimo(pagamento, subtotal, parcelas);
        return new Resultado(Math.abs(obtido - esperado) < DELTA, "retornou " + fmt(obtido));
    }

    private static Resultado acrescimoRejeitado(String pagamento, double subtotal, int parcelas) {
        try {
            double obtido = new ProcessadorPedidos().calcularAcrescimo(pagamento, subtotal, parcelas);
            return new Resultado(false, "retornou " + fmt(obtido) + " (entrada inválida aceita)");
        } catch (IllegalArgumentException e) {
            return new Resultado(true, "IllegalArgumentException: " + e.getMessage());
        } catch (RuntimeException e) {
            return new Resultado(false, e.getClass().getSimpleName() + " não documentada");
        }
    }

    private static Resultado aprovadoComTotal(ProcessadorPedidos p, double[] precos, String pagamento,
                                              boolean vip, int parcelas, double totalEsperado) {
        boolean aprovado = p.processar(precos, pagamento, vip, parcelas);
        double total = p.getUltimoTotal();
        boolean ok = aprovado && Math.abs(total - totalEsperado) < DELTA;
        return new Resultado(ok, "aprovado=" + aprovado + ", total=" + fmt(total));
    }

    private static Resultado rejeitado(ProcessadorPedidos p, double[] precos, String pagamento,
                                       boolean vip, int parcelas, double totalAnterior) {
        boolean aprovado;
        try {
            aprovado = p.processar(precos, pagamento, vip, parcelas);
        } catch (RuntimeException e) {
            return new Resultado(false, e.getClass().getSimpleName() + " lançada por processar");
        }
        double total = p.getUltimoTotal();
        boolean ok = !aprovado && Math.abs(total - totalAnterior) < DELTA;
        return new Resultado(ok, "aprovado=" + aprovado + ", total=" + fmt(total));
    }

    /** Instância que já aprovou um pedido de R$ 80,00 (pré-condição dos testes de estado). */
    private static ProcessadorPedidos comPedidoAprovado() {
        ProcessadorPedidos p = new ProcessadorPedidos();
        if (!p.processar(new double[]{50, 30}, "PIX", false, 1)) {
            throw new IllegalStateException("pré-condição não atendida: pedido de R$ 80,00 não foi aprovado");
        }
        return p;
    }

    private static String fmt(double v) {
        return Double.toString(v);
    }

    // ------------------------------------------------------------------ casos

    private static List<Caso> casos() {
        List<Caso> c = new ArrayList<>();

        // ---- calcularAcrescimo
        c.add(new Caso("CT01", "calcularAcrescimo", "A1", "\"PIX\", 100.0, 1", "-",
                "0.0", () -> acrescimoIgual("PIX", 100, 1, 0.0)));
        c.add(new Caso("CT02", "calcularAcrescimo", "A2", "\"CREDITO\", 100.0, 3", "-",
                "8.0 (8%)", () -> acrescimoIgual("CREDITO", 100, 3, 8.0)));
        c.add(new Caso("CT03", "calcularAcrescimo", "A3", "\"CREDITO\", 100.0, 1", "-",
                "3.0 (3%)", () -> acrescimoIgual("CREDITO", 100, 1, 3.0)));
        c.add(new Caso("CT04", "calcularAcrescimo", "A2 (limite)", "\"CREDITO\", 100.0, 2", "-",
                "8.0 (2 é o menor parcelamento)", () -> acrescimoIgual("CREDITO", 100, 2, 8.0)));
        c.add(new Caso("CT05", "calcularAcrescimo", "A4", "\"BOLETO\", 100.0, 1", "-",
                "IllegalArgumentException", () -> acrescimoRejeitado("BOLETO", 100, 1)));
        c.add(new Caso("CT06", "calcularAcrescimo", "A4", "\"credito\", 100.0, 3", "-",
                "8.0 (crédito em minúsculas)", () -> acrescimoIgual("credito", 100, 3, 8.0)));
        c.add(new Caso("CT07", "calcularAcrescimo", "nó 2 (exceção)", "null, 100.0, 1", "-",
                "IllegalArgumentException", () -> acrescimoRejeitado(null, 100, 1)));
        c.add(new Caso("CT08", "calcularAcrescimo", "A3", "\"CREDITO\", 100.0, 0", "-",
                "IllegalArgumentException", () -> acrescimoRejeitado("CREDITO", 100, 0)));
        c.add(new Caso("CT09", "calcularAcrescimo", "A3", "\"CREDITO\", -100.0, 1", "-",
                "IllegalArgumentException", () -> acrescimoRejeitado("CREDITO", -100, 1)));

        // ---- processar
        c.add(new Caso("CT10", "processar", "P2 + A1", "{50, 30}, \"PIX\", false, 1", "instância nova",
                "aprovado, total 80.0", () -> aprovadoComTotal(new ProcessadorPedidos(),
                        new double[]{50, 30}, "PIX", false, 1, 80.0)));
        c.add(new Caso("CT11", "processar", "P1 + A1", "{}, \"PIX\", false, 1", "instância nova",
                "rejeitado (pedido sem itens)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{}, "PIX", false, 1, 0.0)));
        c.add(new Caso("CT12", "processar", "P3 + A1", "{50, -10}, \"PIX\", false, 1", "instância nova",
                "rejeitado (preço negativo)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{50, -10}, "PIX", false, 1, 0.0)));
        c.add(new Caso("CT13", "processar", "P4 + A1", "{80, 40}, \"PIX\", true, 1", "instância nova",
                "aprovado, total 108.0 (120 - 10%)", () -> aprovadoComTotal(new ProcessadorPedidos(),
                        new double[]{80, 40}, "PIX", true, 1, 108.0)));
        c.add(new Caso("CT14", "processar", "P2 (limite VIP)", "{100}, \"PIX\", true, 1", "instância nova",
                "aprovado, total 100.0 (sem desconto)", () -> aprovadoComTotal(new ProcessadorPedidos(),
                        new double[]{100}, "PIX", true, 1, 100.0)));
        c.add(new Caso("CT15", "processar", "P2 (vip=false)", "{150}, \"PIX\", false, 1", "instância nova",
                "aprovado, total 150.0 (sem desconto)", () -> aprovadoComTotal(new ProcessadorPedidos(),
                        new double[]{150}, "PIX", false, 1, 150.0)));
        c.add(new Caso("CT16", "processar", "P4 + A2", "{80, 40}, \"CREDITO\", true, 3", "instância nova",
                "aprovado, total 116.64 (108 + 8%)", () -> aprovadoComTotal(new ProcessadorPedidos(),
                        new double[]{80, 40}, "CREDITO", true, 3, 116.64)));
        c.add(new Caso("CT17", "processar", "P2 + A3", "{50}, \"CREDITO\", false, 1", "instância nova",
                "aprovado, total 51.5 (50 + 3%)", () -> aprovadoComTotal(new ProcessadorPedidos(),
                        new double[]{50}, "CREDITO", false, 1, 51.5)));
        c.add(new Caso("CT18", "processar", "P6", "null, \"PIX\", false, 1", "instância nova",
                "rejeitado", () -> rejeitado(new ProcessadorPedidos(), null, "PIX", false, 1, 0.0)));
        c.add(new Caso("CT19", "processar", "P6", "null, \"PIX\", false, 1",
                "pedido de 80.0 aprovado antes", "rejeitado; total segue 80.0",
                () -> rejeitado(comPedidoAprovado(), null, "PIX", false, 1, 80.0)));
        c.add(new Caso("CT20", "processar", "P7", "{20}, null, false, 1",
                "pedido de 80.0 aprovado antes", "rejeitado; total segue 80.0",
                () -> rejeitado(comPedidoAprovado(), new double[]{20}, null, false, 1, 80.0)));
        c.add(new Caso("CT21", "processar", "P2 + A4", "{100}, \"BOLETO\", false, 1", "instância nova",
                "rejeitado (forma inválida)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{100}, "BOLETO", false, 1, 0.0)));
        c.add(new Caso("CT22", "processar", "P3 + A1", "{NaN, 50}, \"PIX\", false, 1", "instância nova",
                "rejeitado (preço NaN)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{Double.NaN, 50}, "PIX", false, 1, 0.0)));
        c.add(new Caso("CT23", "processar", "P2 + A1", "{+Infinity}, \"PIX\", false, 1", "instância nova",
                "rejeitado (preço infinito)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{Double.POSITIVE_INFINITY}, "PIX", false, 1, 0.0)));
        c.add(new Caso("CT24", "processar", "P2 + A1", "{0.1, 0.2}, \"PIX\", false, 1", "instância nova",
                "aprovado, total exatamente 0.3", () -> {
                    ProcessadorPedidos p = new ProcessadorPedidos();
                    boolean aprovado = p.processar(new double[]{0.1, 0.2}, "PIX", false, 1);
                    double total = p.getUltimoTotal();
                    return new Resultado(aprovado && total == 0.3, "aprovado=" + aprovado + ", total=" + fmt(total));
                }));
        c.add(new Caso("CT25", "processar", "P2 + A3", "{100}, \"CREDITO\", false, 0", "instância nova",
                "rejeitado (parcelas < 1)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{100}, "CREDITO", false, 0, 0.0)));
        c.add(new Caso("CT26", "processar", "P2 + A1", "{100}, \"PIX\", false, 3", "instância nova",
                "rejeitado (PIX parcelado)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{100}, "PIX", false, 3, 0.0)));
        c.add(new Caso("CT27", "processar", "P3 + A1", "{-10}, \"PIX\", false, 1", "instância nova",
                "rejeitado (único preço negativo)", () -> rejeitado(new ProcessadorPedidos(),
                        new double[]{-10}, "PIX", false, 1, 0.0)));
        return c;
    }

    // ------------------------------------------------------------------ main

    public static void main(String[] args) {
        String versao = args.length > 0 ? args[0] : "?";
        System.out.println("=== Testes de ProcessadorPedidos — versão: " + versao + " ===");
        System.out.println("Java " + System.getProperty("java.version") + " · "
                + System.getProperty("os.name") + " · " + java.time.LocalDateTime.now().withNano(0));
        System.out.println();
        System.out.println(String.format(Locale.ROOT, "%-5s %-18s %-16s %-7s %s", "ID", "MÉTODO", "CAMINHO", "SITUAÇÃO", "ESPERADO  →  OBSERVADO"));
        System.out.println("-".repeat(120));

        int passou = 0, falhou = 0;
        for (Caso caso : casos()) {
            Resultado r;
            try {
                r = caso.execucao.executar();
            } catch (Throwable t) {
                r = new Resultado(false, "erro inesperado: " + t);
            }
            if (r.passou) passou++; else falhou++;
            System.out.println(String.format(Locale.ROOT, "%-5s %-18s %-16s %-8s %s  →  %s",
                    caso.id, caso.metodo, caso.caminho, r.passou ? "PASSOU" : "FALHOU", caso.esperado, r.observado));
        }
        System.out.println("-".repeat(120));
        System.out.println("Total: " + (passou + falhou) + " · passou: " + passou + " · falhou: " + falhou);
        System.exit(falhou == 0 ? 0 : 1);
    }
}
