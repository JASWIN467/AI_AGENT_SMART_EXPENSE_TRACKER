import { useState, useRef, useEffect } from 'react';
import { agentApi } from '../services/api';
import { Card, CardContent, Button } from '../components/ui';
import {
  Send,
  Bot,
  User,
  Trash2,
  Lightbulb,
  CheckCircle2,
  XCircle,
  FileText,
  History,
  Plus,
  ShieldAlert,
} from 'lucide-react';

interface PendingAction {
  actionId: string;
  actionType: string;
  summary: string;
  details: Record<string, unknown>;
  resolved?: 'approved' | 'cancelled';
}

interface Message {
  role: 'USER' | 'ASSISTANT';
  content: string;
  sources?: string;
  timestamp: Date;
  pendingAction?: PendingAction;
}

interface ConversationSummary {
  id: number;
  title: string;
  createdAt: string;
  messages: {
    id: number;
    role: 'USER' | 'ASSISTANT';
    content: string;
    sources?: string;
    createdAt: string;
  }[];
}

const SUGGESTED_QUESTIONS = [
  'How much did I spend this month?',
  'Compare my spending this month vs last month.',
  'Am I exceeding any budgets?',
  'Generate my monthly financial report.',
  'Add a $25 food expense for lunch today.',
  'Summarize my uploaded financial documents.',
];

export default function AiAssistantPage() {
  const [messages, setMessages] = useState<Message[]>([]);
  const [history, setHistory] = useState<ConversationSummary[]>([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [confirmingId, setConfirmingId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [conversationId, setConversationId] = useState<number | undefined>();
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const loadHistory = async () => {
    try {
      const res = await agentApi.getHistory();
      setHistory(res.data.data || []);
    } catch {
      // Non-blocking: history panel remains empty if fetch fails
    }
  };

  useEffect(() => {
    loadHistory();
  }, []);

  const selectConversation = (conv: ConversationSummary) => {
    setConversationId(conv.id);
    setError(null);
    setMessages(
      conv.messages.map((m) => ({
        role: m.role,
        content: m.content,
        sources: m.sources || undefined,
        timestamp: new Date(m.createdAt),
      }))
    );
  };

  const sendMessage = async (question: string) => {
    if (!question.trim() || loading) return;
    setError(null);
    const userMsg: Message = { role: 'USER', content: question, timestamp: new Date() };
    setMessages((prev) => [...prev, userMsg]);
    setInput('');
    setLoading(true);
    try {
      const res = await agentApi.chat({ question, conversationId });
      const data = res.data.data;
      setConversationId(data.conversationId);
      setMessages((prev) => [
        ...prev,
        {
          role: 'ASSISTANT',
          content: data.answer,
          sources: data.sources || undefined,
          timestamp: new Date(data.timestamp),
          pendingAction: data.pendingAction || undefined,
        },
      ]);
      loadHistory();
    } catch (err: unknown) {
      const axiosErr = err as { response?: { status?: number; data?: { message?: string } }; code?: string };
      const status = axiosErr?.response?.status;
      const msg =
        axiosErr?.response?.data?.message ||
        (status === 500 || status === 502 || status === 504 || axiosErr?.code === 'ERR_NETWORK'
          ? 'Cannot connect to the backend server (http://localhost:8080). Please ensure the Spring Boot backend, MySQL, and PostgreSQL are running.'
          : 'Sorry, I encountered an error communicating with the AI agent. Please try again.');
      setError(msg);
      setMessages((prev) => [
        ...prev,
        {
          role: 'ASSISTANT',
          content: msg,
          timestamp: new Date(),
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  const handleConfirmAction = async (actionId: string, approved: boolean) => {
    if (confirmingId) return;
    setConfirmingId(actionId);
    setError(null);
    try {
      const res = await agentApi.confirm({ actionId, approved, conversationId });
      const data = res.data.data;
      setMessages((prev) => [
        ...prev.map((m) =>
          m.pendingAction?.actionId === actionId
            ? {
                ...m,
                pendingAction: {
                  ...m.pendingAction,
                  resolved: approved ? ('approved' as const) : ('cancelled' as const),
                },
              }
            : m
        ),
        {
          role: 'ASSISTANT',
          content: data.answer,
          timestamp: new Date(data.timestamp),
        },
      ]);
      loadHistory();
    } catch (err: unknown) {
      const msg =
        (err as { response?: { data?: { message?: string } } })?.response?.data?.message ||
        'Could not process confirmation. The pending action may have expired.';
      setError(msg);
    } finally {
      setConfirmingId(null);
    }
  };

  const clearConversation = () => {
    setMessages([]);
    setConversationId(undefined);
    setError(null);
  };

  return (
    <div className="flex flex-col h-[calc(100vh-4rem)] space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 dark:text-white">
            AI Personal Finance Agent
          </h1>
          <p className="text-gray-500 dark:text-gray-400 text-sm mt-1">
            Analyze spending, check budgets, manage transactions, and query uploaded documents
          </p>
        </div>
        <div className="flex items-center gap-2">
          <Button variant="outline" size="sm" onClick={clearConversation}>
            <Plus className="w-4 h-4" /> New Chat
          </Button>
          {messages.length > 0 && (
            <Button variant="outline" size="sm" onClick={clearConversation}>
              <Trash2 className="w-4 h-4" /> Clear
            </Button>
          )}
        </div>
      </div>

      {error && (
        <div className="px-4 py-2.5 rounded-xl bg-red-50 dark:bg-red-900/20 border border-red-200 dark:border-red-800 text-xs text-red-700 dark:text-red-300">
          {error}
        </div>
      )}

      <div className="flex-1 flex gap-4 min-h-0">
        {/* Conversation History Sidebar */}
        <div className="hidden lg:block w-60 flex-shrink-0">
          <Card className="h-full flex flex-col">
            <CardContent className="flex-1 overflow-y-auto scrollbar-thin">
              <div className="flex items-center gap-2 mb-3">
                <History className="w-4 h-4 text-blue-600 dark:text-blue-400" />
                <span className="text-sm font-semibold text-gray-900 dark:text-white">
                  History
                </span>
              </div>
              {history.length === 0 ? (
                <p className="text-xs text-gray-400">No previous conversations yet.</p>
              ) : (
                <div className="space-y-1.5">
                  {history.map((conv) => (
                    <button
                      key={conv.id}
                      onClick={() => selectConversation(conv)}
                      className={`w-full text-left px-3 py-2 rounded-lg text-xs truncate transition-colors ${
                        conversationId === conv.id
                          ? 'bg-blue-50 dark:bg-blue-900/30 text-blue-700 dark:text-blue-300 font-medium'
                          : 'text-gray-600 dark:text-gray-400 hover:bg-gray-50 dark:hover:bg-gray-700/50'
                      }`}
                      title={conv.title}
                    >
                      {conv.title}
                    </button>
                  ))}
                </div>
              )}
            </CardContent>
          </Card>
        </div>

        {/* Chat Area */}
        <div className="flex-1 flex flex-col min-w-0">
          <Card className="flex-1 flex flex-col min-h-0">
            <CardContent className="flex-1 overflow-y-auto scrollbar-thin p-4 space-y-4">
              {messages.length === 0 ? (
                <div className="flex flex-col items-center justify-center h-full text-center py-12">
                  <div className="w-16 h-16 bg-blue-100 dark:bg-blue-900/30 rounded-2xl flex items-center justify-center mb-4">
                    <Bot className="w-8 h-8 text-blue-600 dark:text-blue-400" />
                  </div>
                  <h3 className="font-semibold text-gray-900 dark:text-white mb-2">
                    Your Personal Finance AI Agent
                  </h3>
                  <p className="text-sm text-gray-500 dark:text-gray-400 max-w-md">
                    Ask me to analyze your expenses, check budgets, add or update transactions (with your confirmation), or search your uploaded financial documents.
                  </p>
                </div>
              ) : (
                messages.map((msg, i) => (
                  <div
                    key={i}
                    className={`flex gap-3 ${msg.role === 'USER' ? 'flex-row-reverse' : ''}`}
                  >
                    <div
                      className={`w-8 h-8 rounded-full flex items-center justify-center flex-shrink-0 ${
                        msg.role === 'USER' ? 'bg-blue-600' : 'bg-gray-100 dark:bg-gray-700'
                      }`}
                    >
                      {msg.role === 'USER' ? (
                        <User className="w-4 h-4 text-white" />
                      ) : (
                        <Bot className="w-4 h-4 text-gray-600 dark:text-gray-300" />
                      )}
                    </div>
                    <div
                      className={`max-w-[75%] ${
                        msg.role === 'USER' ? 'items-end' : 'items-start'
                      } flex flex-col gap-1.5`}
                    >
                      <div
                        className={`px-4 py-3 rounded-2xl text-sm leading-relaxed ${
                          msg.role === 'USER'
                            ? 'bg-blue-600 text-white rounded-tr-sm'
                            : 'bg-gray-100 dark:bg-gray-700 text-gray-900 dark:text-white rounded-tl-sm'
                        }`}
                      >
                        <p className="whitespace-pre-wrap">{msg.content}</p>
                      </div>

                      {msg.pendingAction && (
                        <div className="w-full p-3.5 rounded-xl border border-amber-200 dark:border-amber-800 bg-amber-50 dark:bg-amber-900/20 space-y-2.5">
                          <div className="flex items-center gap-2 text-xs font-semibold text-amber-800 dark:text-amber-300">
                            <ShieldAlert className="w-4 h-4" />
                            <span>Confirmation Required ({msg.pendingAction.actionType})</span>
                          </div>
                          <p className="text-xs text-gray-700 dark:text-gray-200">
                            {msg.pendingAction.summary}
                          </p>
                          <div className="flex flex-wrap gap-1.5">
                            {Object.entries(msg.pendingAction.details || {}).map(([k, v]) => (
                              <span
                                key={k}
                                className="px-2 py-0.5 rounded bg-white/80 dark:bg-gray-800 text-[11px] text-gray-700 dark:text-gray-300 border border-amber-200/70 dark:border-amber-800/70"
                              >
                                {k}: {String(v)}
                              </span>
                            ))}
                          </div>
                          {msg.pendingAction.resolved ? (
                            <p className="text-xs font-medium text-gray-600 dark:text-gray-300">
                              Status:{' '}
                              {msg.pendingAction.resolved === 'approved'
                                ? 'Approved & Executed'
                                : 'Cancelled'}
                            </p>
                          ) : (
                            <div className="flex gap-2 pt-1">
                              <Button
                                size="sm"
                                disabled={confirmingId === msg.pendingAction.actionId}
                                onClick={() =>
                                  handleConfirmAction(msg.pendingAction!.actionId, true)
                                }
                              >
                                <CheckCircle2 className="w-3.5 h-3.5" /> Approve
                              </Button>
                              <Button
                                variant="outline"
                                size="sm"
                                disabled={confirmingId === msg.pendingAction.actionId}
                                onClick={() =>
                                  handleConfirmAction(msg.pendingAction!.actionId, false)
                                }
                              >
                                <XCircle className="w-3.5 h-3.5" /> Cancel
                              </Button>
                            </div>
                          )}
                        </div>
                      )}

                      {msg.sources && (
                        <div className="flex flex-wrap items-center gap-1.5 px-1">
                          <FileText className="w-3 h-3 text-gray-400" />
                          {msg.sources.split(',').map((src, idx) => (
                            <span
                              key={idx}
                              className="px-2 py-0.5 rounded-full bg-gray-100 dark:bg-gray-700 text-[11px] text-gray-600 dark:text-gray-300"
                            >
                              {src.trim()}
                            </span>
                          ))}
                        </div>
                      )}

                      <p className="text-xs text-gray-400 px-1">
                        {msg.timestamp.toLocaleTimeString([], {
                          hour: '2-digit',
                          minute: '2-digit',
                        })}
                      </p>
                    </div>
                  </div>
                ))
              )}
              {loading && (
                <div className="flex gap-3">
                  <div className="w-8 h-8 rounded-full bg-gray-100 dark:bg-gray-700 flex items-center justify-center">
                    <Bot className="w-4 h-4 text-gray-600 dark:text-gray-300" />
                  </div>
                  <div className="bg-gray-100 dark:bg-gray-700 rounded-2xl rounded-tl-sm px-4 py-3">
                    <div className="flex gap-1">
                      {[0, 1, 2].map((i) => (
                        <div
                          key={i}
                          className="w-2 h-2 bg-gray-400 rounded-full animate-bounce"
                          style={{ animationDelay: `${i * 0.15}s` }}
                        />
                      ))}
                    </div>
                  </div>
                </div>
              )}
              <div ref={bottomRef} />
            </CardContent>

            {/* Input */}
            <div className="px-4 pb-4 pt-2 border-t border-gray-100 dark:border-gray-700">
              <div className="flex gap-2">
                <input
                  value={input}
                  onChange={(e) => setInput(e.target.value)}
                  onKeyDown={(e) => e.key === 'Enter' && !e.shiftKey && sendMessage(input)}
                  placeholder="Ask about your finances or give a command..."
                  className="flex-1 px-4 py-2.5 rounded-xl border border-gray-200 dark:border-gray-600 bg-white dark:bg-gray-800 text-sm text-gray-900 dark:text-white focus:outline-none focus:ring-2 focus:ring-blue-500"
                  disabled={loading}
                />
                <Button onClick={() => sendMessage(input)} disabled={!input.trim() || loading} size="md">
                  <Send className="w-4 h-4" />
                </Button>
              </div>
            </div>
          </Card>
        </div>

        {/* Suggested Questions */}
        <div className="hidden md:block w-64 flex-shrink-0">
          <Card className="h-full">
            <CardContent>
              <div className="flex items-center gap-2 mb-4">
                <Lightbulb className="w-4 h-4 text-yellow-500" />
                <span className="text-sm font-semibold text-gray-900 dark:text-white">
                  Suggested Prompts
                </span>
              </div>
              <div className="space-y-2">
                {SUGGESTED_QUESTIONS.map((q, i) => (
                  <button
                    key={i}
                    onClick={() => sendMessage(q)}
                    disabled={loading}
                    className="w-full text-left px-3 py-2.5 text-xs text-gray-600 dark:text-gray-400 bg-gray-50 dark:bg-gray-700/50 hover:bg-blue-50 dark:hover:bg-blue-900/20 hover:text-blue-600 dark:hover:text-blue-400 rounded-lg transition-colors"
                  >
                    {q}
                  </button>
                ))}
              </div>
              <div className="mt-4 p-3 bg-amber-50 dark:bg-amber-900/20 rounded-lg">
                <p className="text-xs text-amber-700 dark:text-amber-400">
                  All financial figures come from your live database and uploaded documents. Write actions always require your explicit approval.
                </p>
              </div>
            </CardContent>
          </Card>
        </div>
      </div>
    </div>
  );
}
