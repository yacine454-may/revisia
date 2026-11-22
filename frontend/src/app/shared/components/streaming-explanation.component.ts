import { Component, DestroyRef, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { Subscription } from 'rxjs';
import { AiApi } from '../../core/api';

/**
 * [FRONTEND - composant web n°3] Explication d'une question par l'IA, affichée AU FIL DE L'EAU (streaming SSE).
 * Chaque événement "delta" ajoute un morceau de texte ; "done" termine ; "error" affiche un message.
 */
@Component({
  selector: 'app-streaming-explanation',
  imports: [MatButtonModule, MatIconModule],
  template: `
    @if (state() === 'idle') {
      <button mat-stroked-button (click)="start()"><mat-icon>auto_awesome</mat-icon> Expliquer avec l'IA</button>
    } @else {
      <div class="box" aria-live="polite">
        <div class="head"><mat-icon>auto_awesome</mat-icon> Explication de l'IA</div>
        <p class="text">{{ text() }}@if (state() === 'streaming') {<span class="cursor">▍</span>}</p>
        @if (state() === 'error') { <p class="error">{{ error() }}</p> }
        @if (state() !== 'streaming') {
          <button mat-button (click)="start()"><mat-icon>refresh</mat-icon> Réexpliquer</button>
        }
      </div>
    }
  `,
  styles: `
    .box { border-left: 4px solid var(--mat-sys-tertiary); background: var(--mat-sys-surface-container-low);
           padding: 10px 14px; border-radius: 6px; }
    .head { display: flex; align-items: center; gap: 6px; font-weight: 500; color: var(--mat-sys-tertiary); }
    .text { white-space: pre-wrap; line-height: 1.5; margin: 8px 0; }
    .cursor { animation: blink 1s step-start infinite; color: var(--mat-sys-tertiary); }
    .error { color: #b71c1c; }
    @keyframes blink { 50% { opacity: 0; } }
  `,
})
export class StreamingExplanationComponent {
  /** Question à expliquer et contexte (réponse de l'étudiant, bonne réponse, explication de l'enseignant). */
  readonly question = input.required<string>();
  readonly context = input<string>('');

  private readonly ai = inject(AiApi);
  private subscription?: Subscription;

  protected readonly state = signal<'idle' | 'streaming' | 'done' | 'error'>('idle');
  protected readonly text = signal('');
  protected readonly error = signal('');

  constructor() {
    inject(DestroyRef).onDestroy(() => this.subscription?.unsubscribe());
  }

  start(): void {
    this.subscription?.unsubscribe();
    this.text.set('');
    this.state.set('streaming');
    this.subscription = this.ai.explain(this.question(), this.context()).subscribe({
      next: (e) => {
        if (e.event === 'delta') this.text.update((t) => t + JSON.parse(e.data).text);
        else if (e.event === 'done') this.state.set('done');
        else if (e.event === 'error') this.fail(JSON.parse(e.data).message);
      },
      error: () => this.fail("L'assistant IA est indisponible pour le moment."),
      complete: () => { if (this.state() === 'streaming') this.state.set('done'); },
    });
  }

  private fail(message: string): void {
    this.error.set(message);
    this.state.set('error');
  }
}
