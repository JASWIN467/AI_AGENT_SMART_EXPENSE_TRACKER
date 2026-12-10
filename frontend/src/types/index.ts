export interface User {
  id: number;
  fullName: string;
  email: string;
  currency: string;
  theme: string;
}

export interface AuthResponse {
  token: string;
  user: User;
}

export interface Income {
  id: number;
  amount: number;
  category: IncomeCategory;
  description?: string;
  transactionDate: string;
  createdAt: string;
}

export type IncomeCategory = 'SALARY' | 'FREELANCING' | 'BUSINESS' | 'INVESTMENTS' | 'OTHER';

export interface Expense {
  id: number;
  amount: number;
  category: ExpenseCategory;
  description?: string;
  paymentMethod?: PaymentMethod;
  transactionDate: string;
  createdAt: string;
}

export type ExpenseCategory =
  | 'FOOD' | 'TRANSPORTATION' | 'SHOPPING' | 'EDUCATION'
  | 'HEALTHCARE' | 'ENTERTAINMENT' | 'BILLS' | 'RENT' | 'TRAVEL' | 'OTHER';

export type PaymentMethod = 'CASH' | 'CREDIT_CARD' | 'DEBIT_CARD' | 'BANK_TRANSFER' | 'UPI' | 'OTHER';

export interface Budget {
  id: number;
  category: ExpenseCategory;
  limitAmount: number;
  spentAmount: number;
  remainingAmount: number;
  utilizationPercentage: number;
  month: number;
  year: number;
  exceeded: boolean;
}

export interface DashboardSummary {
  totalIncome: number;
  totalExpenses: number;
  balance: number;
  monthlySavings: number;
  totalTransactions: number;
  monthlyIncome: number;
  monthlyExpenses: number;
}

export interface MonthlyTrend {
  month: number;
  year: number;
  income: number;
  expenses: number;
}

export interface CategoryBreakdown {
  category: string;
  amount: number;
  percentage: number;
}

export interface Document {
  id: number;
  fileName: string;
  fileType: string;
  fileSize: number;
  status: 'PENDING' | 'PROCESSING' | 'COMPLETED' | 'FAILED';
  chunkCount?: number;
  uploadedAt: string;
}

export interface ChatMessage {
  id: number;
  role: 'USER' | 'ASSISTANT';
  content: string;
  sources?: string;
  createdAt: string;
}

export interface ChatConversation {
  id: number;
  title: string;
  messages: ChatMessage[];
  createdAt: string;
}

export interface ApiResponse<T> {
  success: boolean;
  message?: string;
  data: T;
}
