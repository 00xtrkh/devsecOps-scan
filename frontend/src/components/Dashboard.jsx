import React from 'react';
import AdminOverview from './AdminOverview.jsx';
import TaskForm from './TaskForm.jsx';
import TaskList from './TaskList.jsx';
import UsersPanel from './UsersPanel.jsx';

export default function Dashboard({
  session, tasks, users, overview, assignee, draft, edit, search, error, notice,
  onLogout, onDraftChange, onAdd, onEdit, onSave, onDelete,
  onSearchChange, onSearch, onClear, onRefresh, onChangeRole, onAssigneeChange, onAssign
}) {
  const isAdmin = session.role === 'ADMIN';
  return <main className="app-layout">
    <header>
      <span className="brand">TASKS<span>LAB</span></span>
      <div className="header-right">
        <span className="lab-pill">{session.role}</span>
        <span>{session.username}</span>
        <button className="secondary" onClick={onLogout}>Déconnexion</button>
      </div>
    </header>
    <div className="content">
      <p className="eyebrow">Tableau de bord / {isAdmin ? 'Administration' : 'Mes tâches'}</p>
      <h1>{isAdmin ? 'Toutes les tâches' : 'Mes tâches'}</h1>
      <p className="muted">Créez, modifiez et suivez l’avancement de votre travail.</p>
      {isAdmin && <AdminOverview overview={overview} />}
      <div className="columns">
        <TaskForm draft={draft} isAdmin={isAdmin} users={users} assignee={assignee}
          onAssigneeChange={onAssigneeChange} onChange={onDraftChange} onSubmit={onAdd} />
        <TaskList tasks={tasks} isAdmin={isAdmin} users={users} edit={edit} search={search}
          onEdit={onEdit} onSave={onSave} onDelete={onDelete}
          onAssign={onAssign}
          onSearchChange={onSearchChange} onSearch={onSearch}
          onClear={onClear} onRefresh={onRefresh} />
      </div>
      {isAdmin && <UsersPanel users={users} onChangeRole={onChangeRole} />}
      {error && <p role="alert" className="error">{error}</p>}
      {notice && <p role="status" className="notice">{notice}</p>}
      <p className="disclaimer">Application vulnérable — laboratoire local uniquement. Aucun identifiant réel.</p>
    </div>
  </main>;
}
