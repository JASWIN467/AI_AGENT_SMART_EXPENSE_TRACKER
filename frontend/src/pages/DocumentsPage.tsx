import { useEffect, useState, useRef } from 'react';
import { documentApi } from '../services/api';
import type { Document } from '../types';
import { Card, CardContent, Button, Badge, Toast } from '../components/ui';
import { Upload, FileText, Trash2, CheckCircle, Clock, AlertCircle, Loader } from 'lucide-react';

export default function DocumentsPage() {
  const [documents, setDocuments] = useState<Document[]>([]);
  const [uploading, setUploading] = useState(false);
  const [toast, setToast] = useState<{ msg: string; type: 'success' | 'error' } | null>(null);
  const fileRef = useRef<HTMLInputElement>(null);

  const showToast = (msg: string, type: 'success' | 'error' = 'success') => {
    setToast({ msg, type });
    setTimeout(() => setToast(null), 3000);
  };

  const load = async () => {
    const res = await documentApi.getAll();
    setDocuments(res.data.data || []);
  };

  useEffect(() => { load(); }, []);

  const handleUpload = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    try {
      await documentApi.upload(file);
      await load();
      showToast('Document uploaded and processing started');
    } catch (err: any) {
      showToast(err.response?.data?.message || 'Upload failed', 'error');
    } finally {
      setUploading(false);
      if (fileRef.current) fileRef.current.value = '';
    }
  };

  const handleDelete = async (id: number) => {
    if (!confirm('Delete this document and its embeddings?')) return;
    try {
      await documentApi.delete(id);
      await load();
      showToast('Document deleted');
    } catch {
      showToast('Failed to delete', 'error');
    }
  };

  const statusIcon = (status: string) => {
    switch (status) {
      case 'COMPLETED': return <CheckCircle className="w-4 h-4 text-green-500" />;
      case 'PROCESSING': return <Loader className="w-4 h-4 text-blue-500 animate-spin" />;
      case 'PENDING': return <Clock className="w-4 h-4 text-yellow-500" />;
      case 'FAILED': return <AlertCircle className="w-4 h-4 text-red-500" />;
      default: return null;
    }
  };

  const statusBadge = (status: string) => {
    const map: Record<string, any> = {
      COMPLETED: 'success', PROCESSING: 'info', PENDING: 'warning', FAILED: 'danger'
    };
    return <Badge variant={map[status] || 'default'}>{status}</Badge>;
  };

  const formatSize = (bytes: number) => {
    if (bytes < 1024) return `${bytes} B`;
    if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${(bytes / (1024 * 1024)).toFixed(1)} MB`;
  };

  return (
    <div className="space-y-6">
      {toast && <Toast message={toast.msg} type={toast.type} onClose={() => setToast(null)} />}
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 dark:text-white">Documents</h1>
          <p className="text-gray-500 dark:text-gray-400 text-sm mt-1">Upload financial documents for AI analysis</p>
        </div>
        <div>
          <input ref={fileRef} type="file" accept=".pdf,.txt,.csv,.docx" onChange={handleUpload} className="hidden" />
          <Button onClick={() => fileRef.current?.click()} loading={uploading}>
            <Upload className="w-4 h-4" /> Upload Document
          </Button>
        </div>
      </div>

      {/* Upload Zone */}
      <div
        className="border-2 border-dashed border-gray-200 dark:border-gray-700 rounded-2xl p-10 text-center cursor-pointer hover:border-blue-400 hover:bg-blue-50/50 dark:hover:bg-blue-900/10 transition-all"
        onClick={() => fileRef.current?.click()}
      >
        <Upload className="w-10 h-10 text-gray-400 mx-auto mb-3" />
        <p className="font-medium text-gray-700 dark:text-gray-300">Drop files here or click to upload</p>
        <p className="text-sm text-gray-400 mt-1">Supports PDF, TXT, CSV, DOCX · Max 10MB</p>
      </div>

      {/* Documents List */}
      {documents.length === 0 ? (
        <Card>
          <CardContent className="flex flex-col items-center justify-center h-40 text-gray-400">
            <FileText className="w-10 h-10 mb-2 opacity-50" />
            <p>No documents uploaded yet</p>
          </CardContent>
        </Card>
      ) : (
        <div className="space-y-3">
          {documents.map(doc => (
            <Card key={doc.id}>
              <CardContent className="flex items-center justify-between py-4">
                <div className="flex items-center gap-4">
                  <div className="w-10 h-10 bg-blue-50 dark:bg-blue-900/30 rounded-xl flex items-center justify-center">
                    <FileText className="w-5 h-5 text-blue-600 dark:text-blue-400" />
                  </div>
                  <div>
                    <p className="font-medium text-gray-900 dark:text-white text-sm">{doc.fileName}</p>
                    <div className="flex items-center gap-2 mt-1">
                      {statusBadge(doc.status)}
                      <span className="text-xs text-gray-400">{formatSize(doc.fileSize)}</span>
                      {doc.chunkCount && <span className="text-xs text-gray-400">{doc.chunkCount} chunks</span>}
                      <span className="text-xs text-gray-400">{new Date(doc.uploadedAt).toLocaleDateString()}</span>
                    </div>
                  </div>
                </div>
                <div className="flex items-center gap-3">
                  {statusIcon(doc.status)}
                  <button onClick={() => handleDelete(doc.id)} className="p-1.5 text-gray-400 hover:text-red-600 hover:bg-red-50 dark:hover:bg-red-900/20 rounded-lg transition-colors">
                    <Trash2 className="w-4 h-4" />
                  </button>
                </div>
              </CardContent>
            </Card>
          ))}
        </div>
      )}

      <Card>
        <CardContent>
          <h3 className="font-semibold text-gray-900 dark:text-white mb-2">How it works</h3>
          <ol className="space-y-2 text-sm text-gray-600 dark:text-gray-400">
            <li className="flex gap-2"><span className="font-bold text-blue-600">1.</span> Upload your financial documents (bank statements, invoices, reports)</li>
            <li className="flex gap-2"><span className="font-bold text-blue-600">2.</span> The system extracts text, splits it into chunks, and generates embeddings</li>
            <li className="flex gap-2"><span className="font-bold text-blue-600">3.</span> Embeddings are stored in a vector database for semantic search</li>
            <li className="flex gap-2"><span className="font-bold text-blue-600">4.</span> Ask the AI Assistant questions — it retrieves relevant document sections to answer</li>
          </ol>
        </CardContent>
      </Card>
    </div>
  );
}
