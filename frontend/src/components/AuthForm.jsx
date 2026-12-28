import React from 'react';

export default function AuthForm({ mode, credentials, error, onChange, onSubmit, onToggle }) {
  return <main className="auth-layout">
    <header>
      <span className="brand">TASKS<span>LAB</span></span>
      <span className="lab-pill">Labo local · Vulnérable</span>
    </header>
    <section className="auth-card">
      <p className="eyebrow">Espace de travail</p>
      <h1>{mode === 'login' ? 'Bienvenue' : 'Créer un compte'}</h1>
      <p>Organisez vos tâches et retrouvez votre équipe.</p>
      <form onSubmit={onSubmit}>
        <label>Identifiant
          <input required autoComplete="username" value={credentials.username}
            onChange={event => onChange({ ...credentials, username: event.target.value })} />
        </label>
        <label>Mot de passe
          <input required type="password" minLength={mode === 'register' ? 8 : undefined}
            autoComplete={mode === 'register' ? 'new-password' : 'current-password'}
            value={credentials.password}
            onChange={event => onChange({ ...credentials, password: event.target.value })} />
        </label>
        <button type="submit">{mode === 'login' ? 'Se connecter' : 'Créer mon compte'}</button>
      </form>
      {error && <p role="alert" className="error">{error}</p>}
      <button className="link-button" type="button" onClick={onToggle}>
        {mode === 'login' ? 'Pas de compte ? Inscrivez-vous' : 'Déjà inscrit ? Connectez-vous'}
      </button>
    </section>
    <p className="disclaimer">Application volontairement vulnérable — laboratoire uniquement. N’utilisez aucun vrai mot de passe.</p>
  </main>;
}
