import { Compra, nomeFormaPagamento } from '../../core/models';

/**
 * Lê um número digitado no padrão brasileiro ("1.234,56", "12,5") ou com ponto ("12.5").
 * Devolve NaN se não for um número.
 */
export function lerNumero(texto: string | number | null | undefined): number {
  if (texto === null || texto === undefined) return NaN;
  let s = String(texto).trim().replace(/\s/g, '');
  if (!s) return NaN;
  if (s.includes(',')) s = s.replace(/\./g, '').replace(',', '.');
  return /^-?\d*\.?\d+$/.test(s) ? Number(s) : NaN;
}

/** Arredonda para centavos do mesmo jeito que o servidor (meio para cima). */
export function centavos(v: number): number {
  return Math.round((v + Number.EPSILON) * 100) / 100;
}

/** Número com vírgula para mostrar num campo de texto ("12,5"). */
export function paraCampo(v: number | null | undefined): string {
  return v === null || v === undefined ? '' : String(v).replace('.', ',');
}

export function qtdBr(v: number): string {
  return v.toLocaleString('pt-BR', { maximumFractionDigits: 2 });
}

export function moedaBr(v: number): string {
  return v.toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });
}

export function dataHoraBr(iso: string): string {
  return new Date(iso).toLocaleString('pt-BR', {
    day: '2-digit', month: '2-digit', year: 'numeric', hour: '2-digit', minute: '2-digit'
  });
}

/** "2026-12-05" → "05/12/2026" */
export function dataCurtaBr(isoDia: string): string {
  const [a, m, d] = isoDia.split('-');
  return `${d}/${m}/${a}`;
}

/** Dia (horário do navegador) de um instante ISO, para comparar datas. */
export function diaDe(iso: string): string {
  return isoDia(new Date(iso));
}

/** Hoje (horário do navegador) no formato yyyy-MM-dd. */
export function isoDia(d: Date = new Date()): string {
  const p = (n: number) => String(n).padStart(2, '0');
  return `${d.getFullYear()}-${p(d.getMonth() + 1)}-${p(d.getDate())}`;
}

export function unidade(u: string): string {
  return u === 'KG' ? 'kg' : 'un';
}

export function pesoTotal(c: { totalKg: number; totalUn: number }): string {
  const partes: string[] = [];
  if (c.totalKg > 0) partes.push(`${qtdBr(c.totalKg)} kg`);
  if (c.totalUn > 0) partes.push(`${qtdBr(c.totalUn)} un`);
  return partes.join(' + ') || '0 kg';
}

/** A compra foi lançada num dia diferente do dia em que aconteceu. */
export function lancadaDepois(c: Compra): boolean {
  return !!c.dataCompra && diaDe(c.dataCompra) !== diaDe(c.createdAt);
}

/** Data e hora da compra; numa compra lançada depois, só o dia (a hora gravada é simbólica). */
export function dataCompraTexto(c: Compra): string {
  const iso = c.dataCompra || c.createdAt;
  return lancadaDepois(c)
    ? new Date(iso).toLocaleDateString('pt-BR', { day: '2-digit', month: '2-digit', year: 'numeric' })
    : dataHoraBr(iso);
}

/** Copia um texto; devolve se deu certo. */
export async function copiarTexto(texto: string): Promise<boolean> {
  try {
    await navigator.clipboard.writeText(texto);
    return true;
  } catch {
    // Navegadores antigos ou sem permissão: cópia pelo jeito antigo
    const area = document.createElement('textarea');
    area.value = texto;
    area.setAttribute('readonly', '');
    area.style.position = 'fixed';
    area.style.opacity = '0';
    document.body.appendChild(area);
    area.select();
    const ok = document.execCommand('copy');
    document.body.removeChild(area);
    return ok;
  }
}

/** Texto do comprovante para compartilhar (WhatsApp, e-mail) ou copiar. */
export function textoComprovante(c: Compra): string {
  const linhas = [
    'COMPROVANTE DE COMPRA',
    `Compra nº ${c.id}`,
    `Data: ${dataCompraTexto(c)}`,
    ...(c.vendedorNome ? [`Vendedor: ${c.vendedorNome}`] : []),
    `Pagamento: ${nomeFormaPagamento(c.formaPagamento)}`,
    ...(c.chavePix ? [`Chave Pix: ${c.chavePix}`] : []),
    `Situação: ${c.cancelada ? 'CANCELADA' : c.statusPagamento === 'PAGO' ? 'Pago' : 'Não pago'}`,
    ...(c.statusPagamento === 'PAGO' && c.pagoEm && !c.cancelada
      ? [`Pago em ${dataHoraBr(c.pagoEm)}${c.pagoPorNome ? ' por ' + c.pagoPorNome : ''}`] : []),
    '',
    ...c.itens.map(i =>
      `${i.materialNome} — ${qtdBr(i.quantidade)} ${unidade(i.unidadeMedida)} × ${moedaBr(i.precoUnitario)} = ${moedaBr(i.valorTotal)}`),
    '',
    `Peso total: ${pesoTotal(c)}`,
    `TOTAL: ${moedaBr(c.valorTotal)}`
  ];
  return linhas.join('\n');
}
