import { Component, DestroyRef, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Subscription } from 'rxjs';
import { Api } from '../../core/api';

/**
 * [FRONTEND - composant web n°3] Explication d'une question par l'IA, affichée au fil de l'eau (SSE) :
 * chaque événement "delta" ajoute un morceau de texte ; "done" termine ; "error" affiche un message.
 */
// [EXPLICATION] COMPOSANT réutilisable : le bouton « Expliquer avec l'IA » et le texte de l'explication, qui
// s'écrit mot après mot.
// Utilisé dans la page de résultat, pour chaque question ratée.
@Component({
  selector: 'app-streaming-explanation',
  imports: [MatButtonModule, MatIconModule],
  template: `
    @if (state() === 'idle') {
      <button mat-stroked-button (click)="start()"><mat-icon>auto_awesome</mat-icon> Expliquer avec l'IA</button>
    } @else {
      <div class="box" aria-live="polite">
        <div class="head"><mat-icon>auto_awesome</mat-icon> Explication de l'IA</div>
        <p>{{ text() }}@if (state() === 'streaming') {<span class="cursor">▍</span>}</p>
        @if (state() === 'error') { <p class="error-text">{{ error() }}</p> }
        @if (state() !== 'streaming') { <button mat-button (click)="start()"><mat-icon>refresh</mat-icon> Réexpliquer</button> }
      </div>
    }
  `,
  styles: `
    .box { border-radius: 14px; padding: 14px 16px; background: var(--info-bg); border-left: 4px solid var(--info); }
    .head { display: flex; align-items: center; gap: 8px; font-weight: 600; color: var(--info); }
    p { white-space: pre-wrap; line-height: 1.6; margin: 8px 0; }
    .cursor { animation: blink 1s step-start infinite; }
    @keyframes blink { 50% { opacity: 0; } }
  `,
})
export class StreamingExplanationComponent {
  /** Question à expliquer et contexte (réponse de l'étudiant, bonne réponse, explication de l'enseignant). */
  readonly question = input.required<string>();
  readonly context = input('');

  private readonly api = inject(Api);
  private subscription?: Subscription;

  protected readonly state = signal<'idle' | 'streaming' | 'done' | 'error'>('idle');
  protected readonly text = signal('');
  protected readonly error = signal('');

  constructor() {
    inject(DestroyRef).onDestroy(() => this.subscription?.unsubscribe()); // quitter la page = couper le flux
  }

  // [EXPLICATION] Clic sur le bouton : demande l'explication à ai-service (SSE). Chaque morceau reçu
  // (événement delta) est ajouté au texte affiché.
  protected start(): void {
    this.subscription?.unsubscribe();
    this.text.set('');
    this.state.set('streaming');
    this.subscription = this.api.explain(this.question(), this.context()).subscribe({
      next: (e) => {
        if (e.event === 'delta') this.text.update((t) => t + JSON.parse(e.data).text);
        else if (e.event === 'error') this.fail(JSON.parse(e.data).message);
      },
      error: () => this.fail("L'assistant IA est indisponible pour le moment."),
      complete: () => this.state() === 'streaming' && this.state.set('done'),
    });
  }

  private fail(message: string): void {
    this.error.set(message);
    this.state.set('error');
  }
}
