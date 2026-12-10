import { useEffect, useState } from 'react';
import { incomeApi, expenseApi } from '../services/api';
import { Income, Expense, IncomeCategory, ExpenseCategory, PaymentMethod } from '../types';
import { Card, CardContent, CardHeader, Button, Input, Select, Modal, Badge, Toast } from '../components/ui';
import { Plus, Pencil, Trash2, TrendingUp, TrendingDown } from 'lucide-react';

const INCOME_CATEGORIES: IncomeCategory[] = ['SALARY','FREELANCING','BUSINESS','INVESTMENTS','OTHER'];
const EXPENSE_CATEGORIES: ExpenseCategory[] = ['FOOD','TRANSPORTATION','SHOPPING','EDUCATION','HEALTHCARE','ENTERTAINMENT','BILLS','RENT','TRAVEL','OTHER'];
const PAYMENT_METHODS: PaymentMethod[] = ['CASH','CREDIT_CARD','DEBIT_CARD','BANK_TRANSFER','UPI','OTHER'];

type Tab = 'income' | 'expenses';

export default function TransactionsPage() {
  const [tab, setTab] = useState<Tab>('expenses');
  const [incomes, setIncomes] = useState<Income[]>([]);
  const [expenses, setExpenses] = useState<Expense[]>([]);
  const [loading, setLoading] = useState(true);
  const [modal, setModal] = useState<{ open: boolean; editing: any }>({ open: false, editing: null });
  const [toast, setToast] = useState<{ msg: string; type: 'success' | 'error' } | null>(null);
  const [form, setForm] = useState<any>({});

  const showToast = (msg: string, type: 'success' | 'error' = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3000);
  };

  const load = async () => {
    setLoading(true);
    const [i, e] = await Promise.all([incomeApi.getAll(), expenseApi.getAll()]);
    setIncomes(i.data.data);
    setExpenses(e.data.data);
    setLoading(false);
  };

  useEffect(() => { load(); }, []);

  const openAdd = () => {
    setForm({ transactionDate: new Date().toISOString().split('T')[0] });
    setModal({ open: true, editing: null });
  };

  const openEdit = (item: any) => {
    setForm({ ...item });
    setModal({ open: true, editing: item });
  };

  const handleSave = async () => {
    try {
      if (tab === 'income') {
        if (modal.editing) await incomeApi.update(modal.editing.id, form);
        else await incomeApi.create(form);
      } else {
        if (modal.editing) await expenseApi.update(modal.editing.id, form);
        else await expenseApi.create(form);
      }
      setModal({ open: false, editing: null });
      await load();
      showToast(modal.editing ? 'Updated successfully' : 'Added successfully');
    } catch (err: any) {
      showToast(err.response?.data?.message || 'Failed to save', 'error');
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Delete this transaction?')) return;
    try {
      if (tab === 'income') await incomeApi.delete(id);
      else await expenseApi.delete(id);
      await load();
      showToast('Deleted successfully');
    } catch {
      showToast('Failed to delete', 'error');
    }
  };

  const items = tab === 'income' ? incomes : expenses;
  const categories = tab === 'income' ? INCOME_CATEGORIES : EXPENSE_CATEGORIES;

  return (
    <div className="space-y-6">
      {toast && <Toast message={toast.msg} type={toast.type} onClose={() => setToast(null)} />}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Transactions</h1>
          <p className="text-gray-500 dark:text-gray-400 text-sm mt-1">Manage your income and expenses</p>
        </div>
        <Button onClick={openAdd}><Plus className="w-4 h-4" /> Add {tab === 'income' ? 'Income' : 'Expense'}</Button>
      </div>

      {/* Tabs */}
      <div className="flex gap-1 bg-gray-100 dark:bg-gray-800 p-1 rounded-xl w-fit">
        {(['expenses', 'income'] as Tab[]).map(t => (
          <button
            key={t}
            onClick={() => setTab(t)}
            className={`flex items-center gap-2 px-4 py-2 rounded-lg text-sm font-medium transition-all ${
              tab === t ? 'bg-white dark:bg-gray-700 text-gray-900 dark:text-white shadow-sm' : 'text-gray-500 dark:text-gray-400'
            }`}
          >
            {t === 'income' ? <TrendingUp className="w-4 h-4 text-green-500" /> : <TrendingDown className="w-4 h-4 text-red-500" />}
            {t.charAt(0).toUpperCase() + t.slice(1)}
          </button>
        ))}
      </div>

      <Card>
        <CardContent className="p-0">
          {loading ? (
            <div className="flex items-center justify-center h-40 text-gray-400">Loading...</div>
          ) : items.length === 0 ? (
            <div className="flex flex-col items-center justify-center h-40 text-gray-400">
              <p>No {tab} records yet</p>
              <Button variant="ghost" size="sm" onClick={openAdd} className="mt-2">
                <Plus className="w-4 h-4" /> Add your first {tab === 'income' ? 'income' : 'expense'}
              </Button>
            </div>
          ) : (
            <div className="divide-y divide-gray-100 dark:divide-gray-700">
              {items.map((item: any) => (
                <div key={item.id} className="flex items-center justify-between px-6 py-4 hover:bg-gray-50 dark:hover:bg-gray-800/50 transition-colors">
                  <div className="flex items-center gap-4">
                    <div className={`w-10 h-10 rounded-xl flex items-center justify-center ${tab === 'income' ? 'bg-green-100 dark:bg-green-900/30' : 'bg-red-100 dark:bg-red-900/30'}`}>
                      {tab === 'income'
                        ? <TrendingUp className="w-5 h-5 text-green-600 dark:text-green-400" />
                        : <TrendingDown className="w-5 h-5 text-red-600 dark:text-red-400" />}
                    </div>
                    <div>
                      <p className="font-medium text-gray-900 dark:text-white text-sm">{item.description || item.category}</p>
                      <div className="flex items-center gap-2 mt-0.5">
                        <Badge variant="default">{item.category}</Badge>
                        <span className="text-xs text-gray-400">{item.transactionDate}</span>
                        {item.paymentMethod && <Badge variant="info">{item.paymentMethod.replace('_', ' ')}</Badge>}
                      </div>
                    </div>
                  </div>
                  <div className="flex items-center gap-4">
                    <span className={`font-semibold ${tab === 'income' ? 'text-green-600 dark:text-green-400' : 'text-red-600 dark:text-red-400'}`}>
                      {tab === 'income' ? '+' : '-'}${Number(item.amount).toLocaleString('en-US', { minimumFractionDigits: 2 })}
                    </span>
                    <div className="flex gap-1">
                      <button onClick={() => openEdit(item)} className="p-1.5 text-gray-400 hover:text-blue-600 hover:bg-blue-50 dark:hover:bg-blue-900/20 rounded-lg transition-colors">
                        <Pencil className="w-4 h-4" />
                      </button>
                      <button onClick={() => handleDelete(item.id)} className="p-1.5 text-gray-400 hover:text-red-600 hover:bg-red-50 dark:hover:bg-red-900/20 rounded-lg transition-colors">
                        <Trash2 className="w-4 h-4" />
                      </button>
                    </div>
                  </div>
                </div>
              ))}
            </div>
          )}
        </CardContent>
      </Card>

      {/* Add/Edit Modal */}
      <Modal open={modal.open} onClose={() => setModal({ open: false, editing: null })}
        title={`${modal.editing ? 'Edit' : 'Add'} ${tab === 'income' ? 'Income' : 'Expense'}`}>
        <div className="space-y-4">
          <Input label="Amount" type="number" step="0.01" min="0.01" value={form.amount || ''}
            onChange={e => setForm((f: any) => ({ ...f, amount: e.target.value }))} placeholder="0.00" />
          <Select label="Category" value={form.category || ''}
            onChange={e => setForm((f: any) => ({ ...f, category: e.target.value }))}>
            <option value="">Select category</option>
            {categories.map(c => <option key={c} value={c}>{c.replace('_', ' ')}</option>)}
          </Select>
          {tab === 'expenses' && (
            <Select label="Payment Method" value={form.paymentMethod || ''}
              onChange={e => setForm((f: any) => ({ ...f, paymentMethod: e.target.value }))}>
              <option value="">Select method</option>
              {PAYMENT_METHODS.map(m => <option key={m} value={m}>{m.replace('_', ' ')}</option>)}
            </Select>
          )}
          <Input label="Description" value={form.description || ''}
            onChange={e => setForm((f: any) => ({ ...f, description: e.target.value }))} placeholder="Optional description" />
          <Input label="Date" type="date" value={form.transactionDate || ''}
            onChange={e => setForm((f: any) => ({ ...f, transactionDate: e.target.value }))} />
          <div className="flex gap-3 pt-2">
            <Button variant="outline" className="flex-1" onClick={() => setModal({ open: false, editing: null })}>Cancel</Button>
            <Button className="flex-1" onClick={handleSave}>Save</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
