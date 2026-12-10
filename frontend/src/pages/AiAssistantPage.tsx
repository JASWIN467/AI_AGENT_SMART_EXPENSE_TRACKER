import { useState, useRef, useEffect } from 'react';
import { aiApi } from '../services/api';
import { Card, CardContent, Button, Spinner } from '../components/ui';
import { Send, Bot, User, Trash2, Lightbulb } from 'lucide-react';

interface Message {
  role: 'USER' | 'ASSISTANT';
  content: string;
  sources?: string;
  timestamp: Date;
}

const SUGGESTED_QUESTIONS = [
  'How much did I spend this month?',
  'What is my highest spending category?',
  'Am I exceeding any budgets?',
  'Compare my income and expenses this year.',
  'Summarize my uploaded financial documents.',
  'What are my top 3 expense categories?',
];

export default function AiAssistantPage() {
  const [messages, setMessages] = useState<Message[]>([]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [conversationId, setConversationId] = useState<number | undefined>();
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const sendMessage = async (question: string) => {
    if (!question.trim() || loading) return;
    const userMsg: Message = { role: 'USER', content: question, timestamp: new Date() };
    setMessages(prev => [...prev, userMsg]);
    setInput('');
    setLoading(true);
    try {
      const res = await aiApi.chat({ question, conversationId });
      const data = res.data.data;
      setConversationId(data.conversationId);
      setMessages(prev => [...prev, {
        role: 'ASSISTANT',
        content: data.answer,
        sources: data.sources,
        timestamp: new Date(data.timestamp),
      }]);
    } catch {
      setMessages(prev => [...prev, {
        role: 'ASSISTANT',
        content: 'Sorry, I encountered an error. Please try again.',
        timestamp: new Date(),
      }]);
    } finally {
      setLoading(false);
    }
  };

  const clearConversation = () => {
    setMessages([]);
    setConversationId(undefined);
  };

  return (
    <div className="flex flex-col h-[calc(100vh-4rem)] space-y-4">
      <div className="flex items-center justify-between">
        <div>
          <h1 className="text-2xl font-bold text-gray-900 dark:text-white">AI Financial Assistant</h1>
          <p className="text-gray-500 dark:text-gray-400 text-sm mt-1">Ask questions about your finances and documents</p>
        </div>
        {messages.length > 0 && (
          <Button variant="outline" size="sm" onClick={clearConversation}>
            <Trash2 className="w-4 h-4" /> Clear
          </Button>
        )}
      </div>

      <div className="flex-1 flex gap-4 min-h-0">
        {/* Chat Area */}
        <div className="flex-1 flex flex-col">
          <Card className="flex-1 flex flex-col min-h-0">
            <CardContent className="flex-1 overflow-y-auto scrollbar-thin p-4 space-y-4">
              {messages.length === 0 ? (
                <div className="flex flex-col items-center justify-center h-full text-center py-12">
                  <div className="w-16 h-16 bg-blue-100 dark:bg-blue-900/30 rounded-2xl flex items-center justify-center mb-4">
                    <Bot className="w-8 h-8 text-blue-600 dark:text-blue-400" />
                  </div>
                  <h3 className="font-semibold text-gray-900 dark:text-white mb-2">Your AI Financial Assistant</h3>
                  <p className="text-sm text-gray-500 dark:text-gray-400 max-w-sm">
                    Ask me anything about your finances. I'll answer using your actual transaction data and uploaded documents.
                  </p>
                </div>
              ) : (
                messages.map((msg, i) => (
                  <div key={i} className={`flex gap-3 ${msg.role === 'USER' ? 'flex-row-reverse' : ''}`}>
                    <div className={`w-8 h-8 rounded-full flex items-center justify-center flex-shrink-0 ${
                      msg.role === 'USER' ? 'bg-blue-600' : 'bg-gray-100 dark:bg-gray-700'
                    }`}>
                      {msg.role === 'USER'
                        ? <User className="w-4 h-4 text-white" />
                        : <Bot className="w-4 h-4 text-gray-600 dark:text-gray-300" />}
                    </div>
                    <div className={`max-w-[75%] ${msg.role === 'USER' ? 'items-end' : 'items-start'} flex flex-col gap-1`}>
                      <div className={`px-4 py-3 rounded-2xl text-sm leading-relaxed ${
                        msg.role === 'USER'
                          ? 'bg-blue-600 text-white rounded-tr-sm'
                          : 'bg-gray-100 dark:bg-gray-700 text-gray-900 dark:text-white rounded-tl-sm'
                      }`}>
                        <p className="whitespace-pre-wrap">{msg.content}</p>
                      </div>
                      {msg.sources && (
                        <p className="text-xs text-gray-400 px-1">Sources: {msg.sources}</p>
                      )}
                      <p className="text-xs text-gray-400 px-1">
                        {msg.timestamp.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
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
                      {[0, 1, 2].map(i => (
                        <div key={i} className="w-2 h-2 bg-gray-400 rounded-full animate-bounce" style={{ animationDelay: `${i * 0.15}s` }} />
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
                  onChange={e => setInput(e.target.value)}
                  onKeyDown={e => e.key === 'Enter' && !e.shiftKey && sendMessage(input)}
                  placeholder="Ask about your finances..."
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
        <div className="w-64 flex-shrink-0">
          <Card className="h-full">
            <CardContent>
              <div className="flex items-center gap-2 mb-4">
                <Lightbulb className="w-4 h-4 text-yellow-500" />
                <span className="text-sm font-semibold text-gray-900 dark:text-white">Suggested Questions</span>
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
                  Answers are grounded in your actual financial data. If information is unavailable, the assistant will say "Information not found."
                </p>
              </div>
            </CardContent>
          </Card>
        </div>
      </div>
    </div>
  );
}
