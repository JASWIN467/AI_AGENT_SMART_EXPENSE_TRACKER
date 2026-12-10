import { useEffect, useState } from 'react';
import { budgetApi } from '../services/api';
import { Budget, ExpenseCategory } from '../types';
import { Card, CardContent, CardHeader, Button, Input, Select, Modal, Badge, ProgressBar, Toast } from '../components/ui';
import { Plus, Pencil, Trash2, AlertTriangle } from 'lucide-react';

const CATEGORIES: ExpenseCategory[] = ['FOOD','TRANSPORTATION','SHOPPING','EDUCATION','HEALTHCARE','ENTERTAINMENT','BILLS','RENT','TRAVEL','OTHER'];

export default function BudgetsPage() {
  const now = new Date();
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear] = useState(now.getFullYear());
  const [budgets, setBudgets] = useState<Budget[]>([]);
  const [loading, setLoading] = useState(true);
  const [modal, setModal] = useState<{ open: boolean; editing: Budget | null }>({ open: false, editing: null });
  const [form, setForm] = useState<any>({ month, year });
  const [toast, setToast] = useState<{ msg: string; type: 'success' | 'error' } | null>(null);

  const showToast = (msg: string, type: 'success' | 'error' = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3000);
  };

  const load = async () => {
    setLoading(true);
    const res = await budgetApi.getAll({ month, year });
    setBudgets(res.data.data);
    setLoading(false);
  };

  useEffect(() => { load(); }, [month, year]);

  const openAdd = () => {
    setForm({ month, year });
    setModal({ open: true, editing: null });
  };

  const openEdit = (b: Budget) => {
    setForm({ category: b.category, limitAmount: b.limitAmount, month: b.month, year: b.year });
    setModal({ open: true, editing: b });
  };

  const handleSave = async () => {
    try {
      if (modal.editing) await budgetApi.update(modal.editing.id, form);
      else await budgetApi.create(form);
      setModal({ open: false, editing: null });
      await load();
      showToast(modal.editing ? 'Budget updated' : 'Budget created');
    } catch (err: any) {
      showToast(err.response?.data?.message || 'Failed to save', 'error');
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Delete this budget?')) return;
    try {
      await budgetApi.delete(id);
      await load();
      showToast('Budget deleted');
    } catch {
      showToast('Failed to delete', 'error');
    }
  };

  const getProgressColor = (pct: number) => {
    if (pct >= 100) return 'red';
    if (pct >= 80) return 'yellow';
    return 'green';
  };

  const MONTHS = ['January','February','March','April','May','June','July','August','September','October','November','December'];

  return (
    <div className="space-y-6">
      {toast && <Toast message={toast.msg} type={toast.type} onClose={() => setToast(null)} />}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Budgets</h1>
          <p className="text-gray-500 dark:text-gray-400 text-sm mt-1">Track your spending limits</p>
        </div>
        <Button onClick={openAdd}><Plus className="w-4 h-4" /> Add Budget</Button>
      </div>

      {/* Period Selector */}
      <div className="flex gap-3">
        <Select value={month} onChange={e => setMonth(Number(e.target.value))} className="w-40">
          {MONTHS.map((m, i) => <option key={i} value={i + 1}>{m}</option>)}
        </Select>
        <Select value={year} onChange={e => setYear(Number(e.target.value))} className="w-28">
          {[2023, 2024, 2025, 2026].map(y => <option key={y} value={y}>{y}</option>)}
        </Select>
      </div>

      {/* Exceeded Alert */}
      {budgets.some(b => b.exceeded) && (
        <div className="flex items-center gap-3 p-4 bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 rounded-xl">
          <AlertTriangle className="w-5 h-5 text-red-500 flex-shrink-0" />
          <p className="text-sm text-red-700 dark:text-red-400">
            You have exceeded {budgets.filter(b => b.exceeded).length} budget(s) this month.
          </p>
        </div>
      )}

      {loading ? (
        <div className="flex items-center justify-center h-40 text-gray-400">Loading...</div>
      ) : budgets.length === 0 ? (
        <Card>
          <CardContent className="flex flex-col items-center justify-center h-40 text-gray-400">
            <p>No budgets for this period</p>
            <Button variant="ghost" size="sm" onClick={openAdd} className="mt-2">
              <Plus className="w-4 h-4" /> Create your first budget
            </Button>
          </CardContent>
        </Card>
      ) : (
        <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
          {budgets.map(b => (
            <Card key={b.id}>
              <CardContent>
                <div className="flex items-center justify-between mb-3">
                  <div className="flex items-center gap-2">
                    <span className="font-semibold text-gray-900 dark:text-white">{b.category.replace('_', ' ')}</span>
                    {b.exceeded && <Badge variant="danger">Exceeded</Badge>}
                    {!b.exceeded && b.utilizationPercentage >= 80 && <Badge variant="warning">Near Limit</Badge>}
                  </div>
                  <div className="flex gap-1">
                    <button onClick={() => openEdit(b)} className="p-1.5 text-gray-400 hover:text-blue-600 hover:bg-blue-50 dark:hover:bg-blue-900/20 rounded-lg transition-colors">
                      <Pencil className="w-4 h-4" />
                    </button>
                    <button onClick={() => handleDelete(b.id)} className="p-1.5 text-gray-400 hover:text-red-600 hover:bg-red-50 dark:hover:bg-red-900/20 rounded-lg transition-colors">
                      <Trash2 className="w-4 h-4" />
                    </button>
                  </div>
                </div>
                <ProgressBar value={b.utilizationPercentage} color={getProgressColor(b.utilizationPercentage)} />
                <div className="flex justify-between mt-2 text-sm">
                  <span className="text-gray-500 dark:text-gray-400">
                    Spent: <span className="font-medium text-gray-900 dark:text-white">${Number(b.spentAmount).toFixed(2)}</span>
                  </span>
                  <span className="text-gray-500 dark:text-gray-400">
                    Limit: <span className="font-medium text-gray-900 dark:text-white">${Number(b.limitAmount).toFixed(2)}</span>
                  </span>
                </div>
                <div className="mt-1 text-xs text-gray-400">
                  {b.utilizationPercentage.toFixed(1)}% used · ${Number(b.remainingAmount).toFixed(2)} remaining
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <Modal open={modal.open} onClose={() => setModal({ open: false, editing: null })}
        title={modal.editing ? 'Edit Budget' : 'Create Budget'}>
        <div className="space-y-4">
          <Select label="Category" value={form.category || ''}
            onChange={e => setForm((f: any) => ({ ...f, category: e.target.value }))}>
            <option value="">Select category</option>
            {CATEGORIES.map(c => <option key={c} value={c}>{c.replace('_', ' ')}</option>)}
          </Select>
          <Input label="Budget Limit ($)" type="number" step="0.01" min="1" value={form.limitAmount || ''}
            onChange={e => setForm((f: any) => ({ ...f, limitAmount: e.target.value }))} placeholder="500.00" />
          <div className="grid grid-cols-2 gap-3">
            <Select label="Month" value={form.month || month}
              onChange={e => setForm((f: any) => ({ ...f, month: Number(e.target.value) }))}>
              {['January','February','March','April','May','June','July','August','September','October','November','December']
                .map((m, i) => <option key={i} value={i + 1}>{m}</option>)}
            </Select>
            <Select label="Year" value={form.year || year}
              onChange={e => setForm((f: any) => ({ ...f, year: Number(e.target.value) }))}>
              {[2023, 2024, 2025, 2026].map(y => <option key={y} value={y}>{y}</option>)}
            </Select>
          </div>
          <div className="flex gap-3 pt-2">
            <Button variant="outline" className="flex-1" onClick={() => setModal({ open: false, editing: null })}>Cancel</Button>
            <Button className="flex-1" onClick={handleSave}>Save</Button>
          </div>
        </div>
      </Modal>
    </div>
  );
}
