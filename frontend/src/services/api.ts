import axios from 'axios';

const api = axios.create({ baseURL: '/api' });

api.interceptors.request.use((config) => {
  const token = localStorage.getItem('token');
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

api.interceptors.response.use(
  (res) => res,
  (err) => {
    if (err.response?.status === 401) {
      localStorage.removeItem('token');
      localStorage.removeItem('user');
      window.location.href = '/login';
    }
    return Promise.reject(err);
  }
);

export default api;

// Auth
export const authApi = {
  register: (data: { fullName: string; email: string; password: string }) =>
    api.post('/auth/register', data),
  login: (data: { email: string; password: string }) =>
    api.post('/auth/login', data),
  getProfile: () => api.get('/auth/profile'),
  updateProfile: (data: { fullName: string; currency?: string; theme?: string }) =>
    api.put('/auth/profile', data),
};

// Income
export const incomeApi = {
  getAll: (params?: { start?: string; end?: string }) =>
    api.get('/income', { params }),
  create: (data: object) => api.post('/income', data),
  update: (id: number, data: object) => api.put(`/income/${id}`, data),
  delete: (id: number) => api.delete(`/income/${id}`),
};

// Expenses
export const expenseApi = {
  getAll: (params?: { start?: string; end?: string; category?: string }) =>
    api.get('/expenses', { params }),
  create: (data: object) => api.post('/expenses', data),
  update: (id: number, data: object) => api.put(`/expenses/${id}`, data),
  delete: (id: number) => api.delete(`/expenses/${id}`),
};

// Budgets
export const budgetApi = {
  getAll: (params?: { month?: number; year?: number }) =>
    api.get('/budgets', { params }),
  create: (data: object) => api.post('/budgets', data),
  update: (id: number, data: object) => api.put(`/budgets/${id}`, data),
  delete: (id: number) => api.delete(`/budgets/${id}`),
};

// Dashboard
export const dashboardApi = {
  getSummary: () => api.get('/dashboard/summary'),
  getTrends: (year?: number) => api.get('/dashboard/trends', { params: { year } }),
  getCategories: (month?: number, year?: number) =>
    api.get('/dashboard/categories', { params: { month, year } }),
};

// Documents
export const documentApi = {
  upload: (file: File) => {
    const form = new FormData();
    form.append('file', file);
    return api.post('/documents/upload', form, {
      headers: { 'Content-Type': 'multipart/form-data' },
    });
  },
  getAll: () => api.get('/documents'),
  delete: (id: number) => api.delete(`/documents/${id}`),
};

// AI
export const aiApi = {
  chat: (data: { question: string; conversationId?: number }) =>
    api.post('/ai/chat', data),
  getHistory: () => api.get('/ai/history'),
};

// AI Agent
export const agentApi = {
  chat: (data: { question: string; conversationId?: number }) =>
    api.post('/agent/chat', data),
  confirm: (data: { actionId: string; approved: boolean; conversationId?: number }) =>
    api.post('/agent/confirm', data),
  getHistory: () => api.get('/agent/history'),
};

// Reports
export const reportApi = {
  exportCsv: (month?: number, year?: number) =>
    api.get('/reports/export/csv', { params: { month, year }, responseType: 'blob' }),
  exportPdf: (month?: number, year?: number) =>
    api.get('/reports/export/pdf', { params: { month, year }, responseType: 'blob' }),
};
