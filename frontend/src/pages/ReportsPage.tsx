import { useState } from 'react';
import { reportApi, dashboardApi } from '../services/api';
import { Card, CardContent, CardHeader, Button, Select, Toast } from '../components/ui';
import { Download, FileText, FileSpreadsheet } from 'lucide-react';

const MONTHS = ['January','February','March','April','May','June','July','August','September','October','November','December'];

export default function ReportsPage() {
  const now = new Date();
  const [month, setMonth] = useState(now.getMonth() + 1);
  const [year, setYear] = useState(now.getFullYear());
  const [loading, setLoading] = useState<'csv' | 'pdf' | null>(null);
  const [toast, setToast] = useState<{ msg: string; type: 'success' | 'error' } | null>(null);

  const showToast = (msg: string, type: 'success' | 'error' = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3000);
  };

  const downloadBlob = (data: Blob, filename: string) => {
    const url = URL.createObjectURL(data);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
  };

  const exportCsv = async () => {
    setLoading('csv');
    try {
      const res = await reportApi.exportCsv(month, year);
      downloadBlob(new Blob([res.data], { type: 'text/csv' }), `report-${year}-${month}.csv`);
      showToast('CSV exported successfully');
    } catch {
      showToast('Export failed', 'error');
    } finally {
      setLoading(null);
    }
  };

  const exportPdf = async () => {
    setLoading('pdf');
    try {
      const res = await reportApi.exportPdf(month, year);
      downloadBlob(new Blob([res.data], { type: 'application/pdf' }), `report-${year}-${month}.pdf`);
      showToast('PDF exported successfully');
    } catch {
      showToast('Export failed', 'error');
    } finally {
      setLoading(null);
    }
  };

  return (
    <div className="space-y-6">
      {toast && <Toast message={toast.msg} type={toast.type} onClose={() => setToast(null)} />}
      <div>
        <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Reports</h1>
        <p className="text-gray-500 dark:text-gray-400 text-sm mt-1">Generate and export financial reports</p>
      </div>

      <Card>
        <CardHeader>
          <h2 className="font-semibold text-gray-900 dark:text-white">Export Report</h2>
        </CardHeader>
        <CardContent>
          <div className="flex flex-wrap items-end gap-4">
            <Select label="Month" value={month} onChange={e => setMonth(Number(e.target.value))} className="w-44">
              {MONTHS.map((m, i) => <option key={i} value={i + 1}>{m}</option>)}
            </Select>
            <Select label="Year" value={year} onChange={e => setYear(Number(e.target.value))} className="w-28">
              {[2023, 2024, 2025, 2026].map(y => <option key={y} value={y}>{y}</option>)}
            </Select>
            <div className="flex gap-3">
              <Button variant="outline" onClick={exportCsv} loading={loading === 'csv'}>
                <FileSpreadsheet className="w-4 h-4" /> Export CSV
              </Button>
              <Button onClick={exportPdf} loading={loading === 'pdf'}>
                <FileText className="w-4 h-4" /> Export PDF
              </Button>
            </div>
          </div>
        </CardContent>
      </Card>

      <div className="grid grid-cols-1 md:grid-cols-2 gap-6">
        <Card>
          <CardContent className="flex items-center gap-4 py-6">
            <div className="w-12 h-12 bg-green-100 dark:bg-green-900/30 rounded-xl flex items-center justify-center">
              <FileSpreadsheet className="w-6 h-6 text-green-600 dark:text-green-400" />
            </div>
            <div>
              <h3 className="font-semibold text-gray-900 dark:text-white">CSV Export</h3>
              <p className="text-sm text-gray-500 dark:text-gray-400">All transactions in spreadsheet format</p>
            </div>
            <Button variant="outline" size="sm" className="ml-auto" onClick={exportCsv} loading={loading === 'csv'}>
              <Download className="w-4 h-4" />
            </Button>
          </CardContent>
        </Card>
        <Card>
          <CardContent className="flex items-center gap-4 py-6">
            <div className="w-12 h-12 bg-red-100 dark:bg-red-900/30 rounded-xl flex items-center justify-center">
              <FileText className="w-6 h-6 text-red-600 dark:text-red-400" />
            </div>
            <div>
              <h3 className="font-semibold text-gray-900 dark:text-white">PDF Report</h3>
              <p className="text-sm text-gray-500 dark:text-gray-400">Formatted financial report with tables</p>
            </div>
            <Button size="sm" className="ml-auto" onClick={exportPdf} loading={loading === 'pdf'}>
              <Download className="w-4 h-4" />
            </Button>
          </CardContent>
        </Card>
      </div>
    </div>
  );
}
