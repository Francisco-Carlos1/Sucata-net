export interface Usuario {
  id: number;
  nome: string;
  login: string;
  role: 'ADMIN' | 'OPERADOR';
}

export interface LoginRequest {
  login: string;
  senha: string;
}

export interface LoginResponse {
  accessToken: string;
  refreshToken: string;
  usuario: Usuario;
}

export interface Material {
  id: number;
  nome: string;
  unidadeMedida: 'KG' | 'UN';
  quantidadeAtual: number;
  estoqueMinimo: number;
  /** Preço de referência, sugerido ao registrar uma compra */
  preco: number;
  /** Custo médio ponderado do estoque */
  custoMedio: number;
  /** Quantidade atual × custo médio */
  valorEstoque: number;
  emAlerta: boolean;
  ativo: boolean;
  createdAt: string;
  updatedAt: string;
}

export interface MaterialRequest {
  nome: string;
  unidadeMedida: 'KG' | 'UN';
  estoqueMinimo: number;
  preco: number;
}

export type TipoMovimentacao = 'ENTRADA' | 'SAIDA' | 'AJUSTE_POSITIVO' | 'AJUSTE_NEGATIVO';

/**
 * Custo médio ponderado após uma compra (mesma regra do backend):
 * (estoque × custoAtual + quantidade × preço) ÷ (estoque + quantidade).
 */
export function calcularCustoMedio(material: Material, quantidade: number, preco: number): number {
  const estoque = Math.max(0, material.quantidadeAtual);
  const total = estoque + quantidade;
  if (total <= 0) return material.custoMedio;
  return (estoque * (material.custoMedio || 0) + quantidade * preco) / total;
}

export interface MovimentacaoRequest {
  materialId: number;
  tipo: TipoMovimentacao;
  quantidade: number;
  /** Preço negociado na compra; só para ENTRADA */
  precoUnitario?: number;
  observacao?: string;
}

export interface Movimentacao {
  id: number;
  materialId: number;
  materialNome: string;
  materialUnidade: string;
  usuarioId: number;
  usuarioNome: string;
  tipo: TipoMovimentacao;
  quantidade: number;
  quantidadeAnterior: number;
  quantidadePosterior: number;
  precoUnitario?: number | null;
  valorTotal?: number | null;
  observacao?: string;
  /** Compra que originou a movimentação (entrada ou cancelamento) */
  compraId?: number | null;
  /** Entrada de compra corrigida depois (vale a entrada nova) */
  substituida?: boolean;
  /** Gerada pela correção de um item de compra */
  correcao?: boolean;
  createdAt: string;
}

/** Nome da movimentação para o Início e o Histórico. Entradas são compras. */
export function rotuloMovimentacao(mov: Pick<Movimentacao, 'tipo' | 'compraId' | 'substituida' | 'correcao'>): string {
  if (mov.compraId && mov.tipo === 'AJUSTE_NEGATIVO' && mov.correcao) return `Correção nº ${mov.compraId}`;
  if (mov.compraId && mov.tipo === 'ENTRADA' && mov.substituida) return `Compra nº ${mov.compraId} (antes da correção)`;
  if (mov.compraId && mov.tipo === 'ENTRADA' && mov.correcao) return `Compra nº ${mov.compraId} (corrigida)`;
  switch (mov.tipo) {
    case 'ENTRADA': return mov.compraId ? `Compra nº ${mov.compraId}` : 'Compra';
    case 'SAIDA': return 'Saída';
    case 'AJUSTE_POSITIVO': return 'Ajuste +';
    case 'AJUSTE_NEGATIVO': return mov.compraId ? `Cancelamento nº ${mov.compraId}` : 'Ajuste −';
    default: return mov.tipo;
  }
}

// ─── Compras ────────────────────────────────────────────────

export type FormaPagamento = 'PIX' | 'DINHEIRO' | 'TRANSFERENCIA' | 'OUTROS';
export type StatusPagamento = 'PAGO' | 'PENDENTE';

export const FORMAS_PAGAMENTO: { valor: FormaPagamento; nome: string }[] = [
  { valor: 'PIX', nome: 'Pix' },
  { valor: 'DINHEIRO', nome: 'Dinheiro' },
  { valor: 'TRANSFERENCIA', nome: 'Transferência' },
  { valor: 'OUTROS', nome: 'Outros' }
];

export function nomeFormaPagamento(f: FormaPagamento): string {
  return FORMAS_PAGAMENTO.find(x => x.valor === f)?.nome ?? f;
}

export interface CompraItemRequest {
  materialId: number;
  quantidade: number;
  precoUnitario: number;
}

export interface CompraRequest {
  vendedorNome?: string;
  chavePix?: string;
  /** yyyy-MM-dd; vazio = agora */
  dataCompra?: string;
  formaPagamento: FormaPagamento;
  statusPagamento: StatusPagamento;
  observacao?: string;
  itens: CompraItemRequest[];
}

export interface CompraItem {
  /** Movimentação de entrada do item (usada para corrigir) */
  movimentacaoId: number;
  materialId: number;
  materialNome: string;
  unidadeMedida: 'KG' | 'UN';
  quantidade: number;
  precoUnitario: number;
  valorTotal: number;
}

export interface Compra {
  /** Número da compra */
  id: number;
  vendedorNome: string | null;
  chavePix: string | null;
  formaPagamento: FormaPagamento;
  statusPagamento: StatusPagamento;
  valorTotal: number;
  totalKg: number;
  totalUn: number;
  observacao: string | null;
  usuarioId: number;
  usuarioNome: string;
  /** Momento da compra (pode ser de um dia anterior ao registro) */
  dataCompra: string;
  /** Quando foi registrada no sistema */
  createdAt: string;
  pagoEm: string | null;
  pagoPorNome: string | null;
  /** Se o usuário logado pode cancelar */
  podeCancelar: boolean;
  cancelada: boolean;
  canceladaEm: string | null;
  canceladaPorNome: string | null;
  corrigidaEm: string | null;
  corrigidaPorNome: string | null;
  motivoCancelamento: string | null;
  itens: CompraItem[];
}

export interface CorrecaoItem {
  quantidade: number;
  precoUnitario: number;
  motivo?: string;
}

export interface CompraFiltro {
  busca?: string;
  /** yyyy-MM-dd, horário de Brasília, inclusive */
  inicio?: string;
  fim?: string;
  materialId?: number | null;
  formaPagamento?: FormaPagamento | null;
  statusPagamento?: StatusPagamento | null;
  canceladas?: boolean;
}

export interface ComprasPendentes {
  quantidade: number;
  valor: number;
}

export interface PendenciaVendedor {
  vendedorNome: string | null;
  chavePix: string | null;
  quantidade: number;
  valor: number;
  desde: string;
  compraIds: number[];
}

export interface UltimoPreco {
  materialId: number;
  preco: number | null;
  data: string | null;
  precoVendedor: number | null;
  dataVendedor: string | null;
}

export interface VendedorSugestao {
  nome: string;
  chavePix: string | null;
}

/** Código para criar ou trocar a senha; a tela monta o link com o endereço do site. */
export interface LinkAcesso {
  caminho: string;
  token: string;
  validadeHoras: number;
  usuario: UserResponse;
}

export interface DashboardData {
  totalMateriais: number;
  totalAlertas: number;
  materiaisEmAlerta: Material[];
  ultimasMovimentacoes: Movimentacao[];
  /** Compras de hoje (horário de Brasília) */
  comprasHoje: number;
  valorComprasHoje: number;
  valorTotalEstoque: number;
}

export interface Page<T> {
  content: T[];
  totalPages: number;
  totalElements: number;
  number: number;
  size: number;
}

export interface ApiError {
  status: number;
  erro: string;
  mensagem: string;
  timestamp: string;
  campos?: { campo: string; mensagem: string }[];
}

export interface UserResponse {
  id: number;
  nome: string;
  login: string;
  email: string;
  role: 'ADMIN' | 'OPERADOR';
  ativo: boolean;
  pendente: boolean;
  createdAt: string;
}

export interface CreateUserRequest {
  nome: string;
  login: string;
  email: string;
  role: 'ADMIN' | 'OPERADOR';
}

// ─── Relatórios ─────────────────────────────────────────────

export type TipoRelatorio = 'ENTRADA' | 'SAIDA';

export interface RelatorioFiltro {
  tipo: TipoRelatorio;
  /** yyyy-MM-dd, horário de Brasília, inclusive */
  inicio: string;
  fim: string;
  materialId?: number | null;
}

export interface ResumoMaterial {
  materialId: number;
  materialNome: string;
  unidadeMedida: 'KG' | 'UN';
  quantidade: number;
  movimentacoes: number;
  /** Só em compras */
  valorTotal: number | null;
  precoMedio: number | null;
  custoMedioAtual: number;
}

export interface ItemRelatorio {
  id: number;
  dataHora: string;
  materialId: number;
  materialNome: string;
  unidadeMedida: 'KG' | 'UN';
  quantidade: number;
  precoUnitario: number | null;
  valorTotal: number | null;
  usuarioNome: string;
  observacao: string | null;
  compraId?: number | null;
  vendedorNome?: string | null;
  situacaoPagamento?: string | null;
}

export interface RelatorioMovimentacoes {
  tipo: TipoRelatorio;
  inicio: string;
  fim: string;
  materialId: number | null;
  materialNome: string | null;
  totalMovimentacoes: number;
  totalMateriais: number;
  totalKg: number;
  totalUn: number;
  valorTotal: number | null;
  resumo: ResumoMaterial[];
  itens: ItemRelatorio[];
}

export interface ItemEstoque {
  materialId: number;
  materialNome: string;
  unidadeMedida: 'KG' | 'UN';
  quantidade: number;
  estoqueMinimo: number;
  custoMedio: number;
  valorEstoque: number;
  emAlerta: boolean;
}

export interface PosicaoEstoque {
  geradoEm: string;
  totalMateriais: number;
  totalEmAlerta: number;
  valorTotal: number;
  itens: ItemEstoque[];
}

// ---------- Coletas ----------
export type StatusColeta = 'PENDENTE' | 'REALIZADA';

export interface Coleta {
  id: number;
  nome: string;
  rua: string;
  numero: string;
  bairro: string;
  telefone: string;
  observacao: string | null;
  status: StatusColeta;
  realizadaEm: string | null;
  usuarioNome: string;
  createdAt: string;
}

export interface ColetaRequest {
  nome: string;
  rua: string;
  numero: string;
  bairro: string;
  telefone: string;
  observacao?: string;
}
