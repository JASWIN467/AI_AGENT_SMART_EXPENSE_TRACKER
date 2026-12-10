import { Link } from 'react-router-dom';
import { Wallet, TrendingUp, Bot, Shield, BarChart3, FileText } from 'lucide-react';

const features = [
  { icon: TrendingUp, title: 'Income & Expense Tracking', desc: 'Record and categorize every transaction with ease.' },
  { icon: BarChart3, title: 'Interactive Analytics', desc: 'Visualize spending patterns with beautiful charts.' },
  { icon: Bot, title: 'AI Financial Assistant', desc: 'Ask natural-language questions about your finances using RAG.' },
  { icon: FileText, title: 'Document Intelligence', desc: 'Upload financial statements and query them with AI.' },
  { icon: Shield, title: 'Budget Management', desc: 'Set limits, track utilization, and get alerts.' },
  { icon: Wallet, title: 'Financial Reports', desc: 'Export monthly and yearly reports as CSV or PDF.' },
];

export default function LandingPage() {
  return (
    <div className="min-h-screen bg-gradient-to-br from-blue-50 via-white to-indigo-50 dark:from-gray-950 dark:via-gray-900 dark:to-gray-950">
      {/* Nav */}
      <nav className="flex items-center justify-between px-8 py-5 max-w-7xl mx-auto">
        <div className="flex items-center gap-3">
          <div className="w-9 h-9 bg-blue-600 rounded-xl flex items-center justify-center">
            <Wallet className="w-5 h-5 text-white" />
          </div>
          <span className="font-bold text-xl text-gray-900 dark:text-white">SmartExpense</span>
        </div>
        <div className="flex items-center gap-3">
          <Link to="/login" className="px-4 py-2 text-sm font-medium text-gray-700 dark:text-gray-300 hover:text-blue-600 transition-colors">
            Sign In
          </Link>
          <Link to="/register" className="px-4 py-2 text-sm font-medium bg-blue-600 text-white rounded-lg hover:bg-blue-700 transition-colors">
            Get Started
          </Link>
        </div>
      </nav>

      {/* Hero */}
      <section className="max-w-7xl mx-auto px-8 py-24 text-center">
        <div className="inline-flex items-center gap-2 px-4 py-2 bg-blue-100 dark:bg-blue-900/30 text-blue-700 dark:text-blue-400 rounded-full text-sm font-medium mb-8">
          <Bot className="w-4 h-4" />
          AI-Powered with RAG Technology
        </div>
        <h1 className="text-5xl md:text-6xl font-bold text-gray-900 dark:text-white mb-6 leading-tight">
          Smart Financial Management<br />
          <span className="text-blue-600">Powered by AI</span>
        </h1>
        <p className="text-xl text-gray-600 dark:text-gray-400 mb-10 max-w-2xl mx-auto">
          Track expenses, manage budgets, and get AI-powered insights from your financial data and uploaded documents.
        </p>
        <div className="flex items-center justify-center gap-4">
          <Link to="/register" className="px-8 py-4 bg-blue-600 text-white font-semibold rounded-xl hover:bg-blue-700 transition-all shadow-lg shadow-blue-200 dark:shadow-none">
            Start for Free
          </Link>
          <Link to="/login" className="px-8 py-4 border border-gray-300 dark:border-gray-600 text-gray-700 dark:text-gray-300 font-semibold rounded-xl hover:bg-gray-50 dark:hover:bg-gray-800 transition-all">
            Sign In
          </Link>
        </div>
      </section>

      {/* Features */}
      <section className="max-w-7xl mx-auto px-8 py-16">
        <h2 className="text-3xl font-bold text-center text-gray-900 dark:text-white mb-12">Everything you need</h2>
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6">
          {features.map(({ icon: Icon, title, desc }) => (
            <div key={title} className="bg-white dark:bg-gray-800 rounded-2xl p-6 shadow-sm border border-gray-100 dark:border-gray-700 hover:shadow-md transition-shadow">
              <div className="w-12 h-12 bg-blue-50 dark:bg-blue-900/30 rounded-xl flex items-center justify-center mb-4">
                <Icon className="w-6 h-6 text-blue-600 dark:text-blue-400" />
              </div>
              <h3 className="font-semibold text-gray-900 dark:text-white mb-2">{title}</h3>
              <p className="text-sm text-gray-600 dark:text-gray-400">{desc}</p>
            </div>
          ))}
        </div>
      </section>

      <footer className="text-center py-8 text-sm text-gray-500 dark:text-gray-400">
        © 2025 SmartExpense Tracker. Built with Spring Boot + React + AI.
      </footer>
    </div>
  );
}
