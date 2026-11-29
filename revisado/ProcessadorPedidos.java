import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * Processa pedidos: soma os preços dos itens, aplica o desconto VIP e o
 * acréscimo da forma de pagamento, e registra o total do pedido aprovado.
 *
 * <p>Versão revisada do código legado (pasta {@code original/}). As mudanças
 * em relação ao original estão comentadas com a marca {@code [REV-n]}, que
 * corresponde à numeração da seção 8 do README.</p>
 *
 * <p>Regras de negócio mantidas do original:</p>
 * <ul>
 *   <li>PIX: sem acréscimo;</li>
 *   <li>CRÉDITO à vista (1 parcela): acréscimo de 3%;</li>
 *   <li>CRÉDITO parcelado (2 ou mais parcelas): acréscimo de 8%;</li>
 *   <li>cliente VIP com subtotal acima de R$ 100,00: desconto de 10%,
 *       aplicado antes do acréscimo.</li>
 * </ul>
 *
 * <p>Esta classe guarda estado ({@code ultimoTotal}, {@code aprovado}) e não é
 * segura para uso concorrente: cada thread deve usar sua própria instância.</p>
 */
public class ProcessadorPedidos {

    /** Formas de pagamento aceitas. [REV-4] */
    public enum FormaPagamento {
        PIX,
        CREDITO;

        /**
         * Converte o texto recebido em uma forma de pagamento, sem diferenciar
         * maiúsculas de minúsculas e ignorando espaços nas pontas.
         *
         * @param valor texto informado pelo chamador
         * @return a forma correspondente, ou {@code null} se o texto for nulo,
         *         vazio ou não corresponder a nenhuma forma aceita
         */
        static FormaPagamento buscar(String valor) {
            if (valor == null) {
                return null;
            }
            String normalizado = valor.trim().toUpperCase(Locale.ROOT);
            for (FormaPagamento forma : values()) {
                if (forma.name().equals(normalizado)) {
                    return forma;
                }
            }
            return null;
        }
    }

    // [REV-6] Números mágicos do original viraram constantes nomeadas, e os
    // valores monetários passaram a usar BigDecimal (o original usava double).
    private static final BigDecimal TAXA_CREDITO_A_VISTA = new BigDecimal("0.03");
    private static final BigDecimal TAXA_CREDITO_PARCELADO = new BigDecimal("0.08");
    private static final BigDecimal FATOR_DESCONTO_VIP = new BigDecimal("0.90");
    private static final BigDecimal LIMITE_DESCONTO_VIP = new BigDecimal("100.00");
    private static final int CASAS_DECIMAIS = 2;
    private static final RoundingMode ARREDONDAMENTO = RoundingMode.HALF_UP;

    /** Total do último pedido aprovado. Não é alterado por pedidos rejeitados. */
    private BigDecimal ultimoTotal = BigDecimal.ZERO.setScale(CASAS_DECIMAIS);

    /** Resultado do último processamento. [REV-1] Reiniciado a cada chamada. */
    private boolean aprovado = false;

    /** Motivo da última rejeição, ou {@code null} se o último pedido foi aprovado. */
    private String motivoRejeicao = null;

    /**
     * Calcula o acréscimo de uma forma de pagamento sobre um subtotal.
     *
     * @param pagamento "PIX" ou "CREDITO" (maiúsculas ou minúsculas)
     * @param subtotal  valor finito e maior ou igual a zero
     * @param parcelas  1 para PIX; 1 ou mais para crédito
     * @return o acréscimo, arredondado em 2 casas decimais
     * @throws IllegalArgumentException se algum parâmetro for inválido [REV-3]
     */
    public double calcularAcrescimo(String pagamento, double subtotal, int parcelas) {
        FormaPagamento forma = FormaPagamento.buscar(pagamento);
        if (forma == null) {
            throw new IllegalArgumentException("Forma de pagamento inválida: " + pagamento);
        }
        String erroParcelas = validarParcelas(forma, parcelas);
        if (erroParcelas != null) {
            throw new IllegalArgumentException(erroParcelas);
        }
        if (!valorMonetarioValido(subtotal)) {
            throw new IllegalArgumentException("Subtotal inválido: " + subtotal);
        }
        return calcularAcrescimo(forma, paraMoeda(subtotal), parcelas).doubleValue();
    }

    /**
     * Processa um pedido. O pedido só é aprovado se todos os dados forem
     * válidos; caso contrário, é rejeitado e o motivo fica disponível em
     * {@link #getMotivoRejeicao()}.
     *
     * @param precos    preços dos itens: ao menos um, todos finitos e maiores ou iguais a zero
     * @param pagamento "PIX" ou "CREDITO"
     * @param vip       se o cliente é VIP
     * @param parcelas  número de parcelas (1 para PIX)
     * @return {@code true} se o pedido foi aprovado, {@code false} se foi rejeitado
     */
    public boolean processar(double[] precos, String pagamento, boolean vip, int parcelas) {
        // [REV-1] O estado é reiniciado a cada chamada: um pedido rejeitado
        // nunca herda a aprovação do pedido anterior.
        aprovado = false;
        motivoRejeicao = validarPedido(precos, pagamento, parcelas);

        // [REV-2] Não há mais try/catch vazio: entradas inválidas são
        // detectadas antes do cálculo e o motivo é registrado.
        if (motivoRejeicao != null) {
            return false;
        }

        BigDecimal subtotal = somarPrecos(precos);
        if (vip && subtotal.compareTo(LIMITE_DESCONTO_VIP) > 0) {
            subtotal = subtotal.multiply(FATOR_DESCONTO_VIP).setScale(CASAS_DECIMAIS, ARREDONDAMENTO);
        }
        FormaPagamento forma = FormaPagamento.buscar(pagamento);
        BigDecimal total = subtotal.add(calcularAcrescimo(forma, subtotal, parcelas));

        // [REV-7] O teste "total >= 0" do original foi removido: com os preços
        // validados, o total nunca é negativo (o ramo era inalcançável).
        ultimoTotal = total;
        aprovado = true;
        return true;
    }

    /** @return o total do último pedido aprovado */
    public double getUltimoTotal() {
        return ultimoTotal.doubleValue();
    }

    /** @return se o último pedido processado foi aprovado */
    public boolean isAprovado() {
        return aprovado;
    }

    /** @return o motivo da última rejeição, ou {@code null} se o último pedido foi aprovado */
    public String getMotivoRejeicao() {
        return motivoRejeicao;
    }

    // ------------------------------------------------------------------ apoio

    /** Regra do acréscimo, já com os dados validados. */
    private BigDecimal calcularAcrescimo(FormaPagamento forma, BigDecimal subtotal, int parcelas) {
        switch (forma) {
            case PIX:
                return BigDecimal.ZERO.setScale(CASAS_DECIMAIS);
            case CREDITO:
                BigDecimal taxa = parcelas > 1 ? TAXA_CREDITO_PARCELADO : TAXA_CREDITO_A_VISTA;
                return subtotal.multiply(taxa).setScale(CASAS_DECIMAIS, ARREDONDAMENTO);
            default:
                // [REV-4] Só é alcançado se uma nova forma for criada no enum sem
                // regra de acréscimo: falha de forma explícita em vez de cobrar zero.
                throw new IllegalStateException("Forma de pagamento sem regra de acréscimo: " + forma);
        }
    }

    /**
     * Valida o pedido inteiro. [REV-3] [REV-5]
     *
     * @return a mensagem do primeiro problema encontrado, ou {@code null} se o pedido for válido
     */
    private String validarPedido(double[] precos, String pagamento, int parcelas) {
        if (precos == null) {
            return "Lista de preços não informada.";
        }
        if (precos.length == 0) {
            return "Pedido sem itens.";
        }
        for (int i = 0; i < precos.length; i++) {
            if (!valorMonetarioValido(precos[i])) {
                return "Preço inválido no item " + (i + 1) + ": " + precos[i];
            }
        }
        FormaPagamento forma = FormaPagamento.buscar(pagamento);
        if (forma == null) {
            return "Forma de pagamento inválida: " + pagamento;
        }
        return validarParcelas(forma, parcelas);
    }

    /** @return a mensagem de erro, ou {@code null} se o número de parcelas for válido */
    private static String validarParcelas(FormaPagamento forma, int parcelas) {
        if (parcelas < 1) {
            return "Número de parcelas deve ser no mínimo 1: " + parcelas;
        }
        if (forma == FormaPagamento.PIX && parcelas != 1) {
            return "PIX não permite parcelamento: " + parcelas + " parcelas.";
        }
        return null;
    }

    /** Um valor monetário válido é finito (não NaN nem infinito) e não negativo. */
    private static boolean valorMonetarioValido(double valor) {
        return !Double.isNaN(valor) && !Double.isInfinite(valor) && valor >= 0;
    }

    private static BigDecimal somarPrecos(double[] precos) {
        BigDecimal soma = BigDecimal.ZERO;
        for (double preco : precos) {
            soma = soma.add(paraMoeda(preco));
        }
        return soma.setScale(CASAS_DECIMAIS, ARREDONDAMENTO);
    }

    /** BigDecimal.valueOf usa a representação decimal do double (0.1 vira 0.1, e não 0.1000000000000000055…). */
    private static BigDecimal paraMoeda(double valor) {
        return BigDecimal.valueOf(valor).setScale(CASAS_DECIMAIS, ARREDONDAMENTO);
    }
}
