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
  createdAt: string;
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
