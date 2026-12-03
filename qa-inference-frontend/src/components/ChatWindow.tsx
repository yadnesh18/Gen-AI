import React, { useState } from 'react';
import { useChat } from '../hooks/useChat';
import { useHealth } from '../hooks/useHealth';
import { useSettings } from '../hooks/useSettings';
import { useTheme } from '../hooks/useTheme';
import { DEMO_USERS, type UserIdentity } from '../types/wealth';
import { AgentWorkspace } from './AgentWorkspace';
import { ChatInput } from './ChatInput';
import { DocumentsAndReports } from './DocumentsAndReports';
import { type ActiveTab, Header } from './Header';
import { MessageList } from './MessageList';
import { MockBanner } from './MockBanner';
import { PipelineInspector } from './PipelineInspector';
import { SettingsDrawer } from './SettingsDrawer';
import { VariationsPanel } from './VariationsPanel';
import { WealthDashboard } from './WealthDashboard';

export const ChatWindow: React.FC = () => {
  const { isDark, toggleTheme } = useTheme();
  const { settings, updateSetting, resetSettings } = useSettings();
  const [isSettingsOpen, setIsSettingsOpen] = useState(false);
  const [activeTab, setActiveTab] = useState<ActiveTab>('chat');
  const [currentUser, setCurrentUser] = useState<UserIdentity>(DEMO_USERS[0]);

  // Health poll against backend
  const {
    status: healthStatus,
    isChecking: isCheckingHealth,
    lastChecked: lastCheckedHealth,
    checkNow: refreshHealth,
  } = useHealth(settings.apiBaseUrl, settings.mockApi, 30000);

  // Chat management hook
  const {
    messages,
    isLoading,
    sendMessage,
    retryMessage,
    cancelRequest,
    clearChat,
  } = useChat(settings);

  // Auto-switch to mock mode recommendation if backend is offline on startup
  const handleEnableMock = () => {
    updateSetting('mockApi', true);
  };

  const handleSelectSamplePrompt = (prompt: string, context?: string) => {
    sendMessage(prompt, context);
  };

  return (
    <div className="flex flex-col h-screen w-full bg-gray-50 dark:bg-gray-950 text-gray-900 dark:text-gray-100 transition-colors">
      {/* Header */}
      <Header
        activeTab={activeTab}
        onChangeTab={setActiveTab}
        currentUser={currentUser}
        onChangeUser={setCurrentUser}
        healthStatus={healthStatus}
        isCheckingHealth={isCheckingHealth}
        lastCheckedHealth={lastCheckedHealth}
        onRefreshHealth={refreshHealth}
        onNewChat={clearChat}
        onOpenSettings={() => setIsSettingsOpen(true)}
        isDark={isDark}
        onToggleTheme={toggleTheme}
        isMockMode={settings.mockApi}
        messageCount={messages.length}
      />

      {/* Mock or Offline Banner */}
      <MockBanner
        isMockMode={settings.mockApi}
        healthStatus={healthStatus}
        onEnableMock={handleEnableMock}
        onOpenSettings={() => setIsSettingsOpen(true)}
      />

      {activeTab === 'chat' && (
        <main className="flex-1 flex flex-col w-full max-w-3xl mx-auto overflow-hidden px-2 sm:px-4">
          {/* Messages */}
          <MessageList
            messages={messages}
            isLoading={isLoading}
            onRetry={retryMessage}
            onSelectSamplePrompt={handleSelectSamplePrompt}
          />

          {/* Bottom Input Area */}
          <div className="py-3 px-1 sm:px-0">
            <ChatInput
              onSendMessage={sendMessage}
              isLoading={isLoading}
              onCancelRequest={cancelRequest}
            />
          </div>
        </main>
      )}

      {activeTab === 'agent' && (
        <AgentWorkspace
          key={currentUser.userId}
          apiBaseUrl={settings.apiBaseUrl}
          currentUser={currentUser}
        />
      )}

      {activeTab === 'dashboard' && (
        <WealthDashboard
          key={currentUser.userId}
          apiBaseUrl={settings.apiBaseUrl}
          currentUser={currentUser}
        />
      )}

      {activeTab === 'docs' && (
        <DocumentsAndReports
          key={currentUser.userId}
          apiBaseUrl={settings.apiBaseUrl}
          currentUser={currentUser}
        />
      )}

      {activeTab === 'pipeline' && (
        <PipelineInspector apiBaseUrl={settings.apiBaseUrl} />
      )}

      {activeTab === 'variations' && (
        <VariationsPanel apiBaseUrl={settings.apiBaseUrl} />
      )}

      {/* Settings Drawer */}
      <SettingsDrawer
        isOpen={isSettingsOpen}
        onClose={() => setIsSettingsOpen(false)}
        settings={settings}
        onUpdateSetting={updateSetting}
        onResetSettings={resetSettings}
        isBackendHealthy={healthStatus === 'UP'}
      />
    </div>
  );
};
