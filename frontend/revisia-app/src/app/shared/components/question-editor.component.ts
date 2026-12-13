import { Component, computed, effect, input, output, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Question, QuestionInput, QuestionType, QUESTION_TYPE_LABELS } from '../../core/models';

type EditableChoice = { text: string; correct: boolean };

const EMPTY_CHOICES: EditableChoice[] = [
  { text: '', correct: true }, { text: '', correct: false }, { text: '', correct: false }, { text: '', correct: false },
];
const TRUE_FALSE_CHOICES: EditableChoice[] = [{ text: 'Vrai', correct: true }, { text: 'Faux', correct: false }];
const TYPES: QuestionType[] = ['SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'TRUE_FALSE'];

/**
 * [FRONTEND - composant web n°2] Éditeur d'une question : type, énoncé, réponses, bonne(s) réponse(s), explication, image.
 * Sert aussi à CRÉER une question (question = null). Il ne parle pas au backend :
 * il émet "save" / "remove" / "imageSelected", et la page de relecture appelle l'API.
 */
// [EXPLICATION] COMPOSANT réutilisable : l'ÉDITEUR d'une question, utilisé dans la page de relecture
// (review).
// Il ne parle pas au backend : il prévient la page (save, remove, imageSelected) et c'est la page qui appelle
// l'API.
@Component({
  selector: 'app-question-editor',
  imports: [FormsModule, MatFormFieldModule, MatInputModule, MatButtonModule, MatIconModule],
  template: `
    <section class="card" [class.dirty]="dirty()">
      <header class="row">
        <h3>{{ question() ? 'Question ' + index() : 'Nouvelle question' }}</h3>
        @if (question(); as q) {
          <span class="chip" [class.primary]="q.aiGenerated">
            <mat-icon>{{ q.aiGenerated ? 'auto_awesome' : 'person' }}</mat-icon>{{ q.aiGenerated ? "Proposée par l'IA" : 'Enseignant' }}
          </span>
        }
      </header>
      @if (question()?.imageUrl) { <img [src]="question()!.imageUrl" alt="Illustration de la question" /> }

      <!-- [EXPLICATION] Choix du type de question : une bonne réponse, plusieurs bonnes réponses, ou Vrai/Faux. -->
      <div class="types" role="radiogroup" aria-label="Type de question">
        @for (t of types; track t) {
          <button type="button" class="type" [class.selected]="type() === t" (click)="changeType(t)" [disabled]="readonly()"
                  role="radio" [attr.aria-checked]="type() === t">{{ typeLabels[t] }}</button>
        }
      </div>

      <!-- [EXPLICATION] Champ de l'énoncé de la question. -->
      <mat-form-field appearance="outline" class="full-width">
        <mat-label>Énoncé</mat-label>
        <textarea matInput rows="2" [(ngModel)]="statement" [readonly]="readonly()"></textarea>
      </mat-form-field>

      <p class="muted small">{{ hint() }}</p>
      <!-- [EXPLICATION] Une ligne par réponse : le rond (ou la case) marque la bonne réponse, puis le texte de la réponse. -->
      @for (choice of choices(); track $index; let i = $index) {
        <div class="choice" [class.correct]="choice.correct">
          <button type="button" class="mark" (click)="toggleCorrect(i)" [disabled]="readonly()" [attr.aria-label]="'Bonne réponse : ' + (i + 1)">
            <mat-icon>{{ multiple() ? (choice.correct ? 'check_box' : 'check_box_outline_blank')
                                     : (choice.correct ? 'check_circle' : 'radio_button_unchecked') }}</mat-icon>
          </button>
          <input [value]="choice.text" (input)="setText(i, $any($event.target).value)" [readonly]="readonly() || trueFalse()"
                 [placeholder]="'Réponse ' + (i + 1)" />
          @if (!readonly() && !trueFalse()) {
            <button mat-icon-button type="button" (click)="removeChoice(i)" [disabled]="choices().length <= 2" aria-label="Supprimer cette réponse">
              <mat-icon>close</mat-icon>
            </button>
          }
        </div>
      }
      @if (!readonly() && !trueFalse() && choices().length < 6) {
        <button mat-button type="button" (click)="addChoice()"><mat-icon>add</mat-icon> Ajouter une réponse</button>
      }

      <!-- [EXPLICATION] Explication montrée à l'étudiant après la correction. -->
      <mat-form-field appearance="outline" class="full-width explanation">
        <mat-label>Explication (montrée à l'étudiant après correction)</mat-label>
        <textarea matInput rows="2" [(ngModel)]="explanation" [readonly]="readonly()"></textarea>
      </mat-form-field>

      @if (!readonly()) {
        <!-- [EXPLICATION] Boutons du bas : Image, Supprimer et Enregistrer (grisé tant qu'il y a un problème ou rien de modifié). -->
        <footer class="row">
          @if (problem()) { <span class="problem"><mat-icon>warning</mat-icon>{{ problem() }}</span> }
          <span class="spacer"></span>
          @if (question()) {
            <label mat-button class="image"><mat-icon>image</mat-icon> Image
              <input type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden (change)="pickImage($event)" />
            </label>
            <button mat-button class="danger" (click)="remove.emit()"><mat-icon>delete</mat-icon> Supprimer</button>
          }
          <button mat-flat-button (click)="submit()" [disabled]="!!problem() || !dirty()">
            <mat-icon>{{ question() ? 'save' : 'add' }}</mat-icon> {{ question() ? 'Enregistrer' : 'Ajouter' }}
          </button>
        </footer>
      }
    </section>
  `,
  styles: `
    .card { display: flex; flex-direction: column; gap: 10px; transition: border-color 0.2s; }
    .card.dirty { border-color: var(--mat-sys-primary); }
    h3 { font: var(--mat-sys-title-medium); font-weight: 600; }
    img { max-height: 180px; align-self: flex-start; border-radius: 12px; }
    .types { display: flex; gap: 6px; flex-wrap: wrap; }
    .type { padding: 6px 12px; border-radius: 999px; border: 1px solid var(--mat-sys-outline-variant); background: none; color: inherit;
            font: var(--mat-sys-label-large); cursor: pointer; }
    .type.selected { background: var(--mat-sys-secondary-container); color: var(--mat-sys-on-secondary-container); border-color: transparent; }
    .type:disabled { cursor: default; }
    .choice { display: flex; align-items: center; gap: 6px; padding: 4px 6px 4px 4px; border-radius: 12px;
              border: 1px solid var(--mat-sys-outline-variant); }
    .choice.correct { border-color: var(--ok); background: var(--ok-bg); }
    .choice input { flex: 1; min-width: 0; height: 40px; border: 0; outline: 0; background: none; color: inherit; font: inherit; }
    .mark { display: grid; place-items: center; width: 40px; height: 40px; border: 0; border-radius: 50%; background: none;
            color: var(--mat-sys-on-surface-variant); cursor: pointer; }
    .correct .mark { color: var(--ok); }
    .explanation { margin-top: 8px; }
    .problem { display: flex; align-items: center; gap: 6px; color: var(--warn); font: var(--mat-sys-body-medium); }
    .image { display: inline-flex; align-items: center; gap: 6px; cursor: pointer; }
    .danger { color: var(--bad); }
  `,
})
// [EXPLICATION] LOGIQUE de l'éditeur. input = ce que la page lui donne (la question) ; output = ce qu'il
// renvoie à la page.
export class QuestionEditorComponent {
  readonly question = input<Question | null>(null);
  readonly index = input(1);
  /** Quiz publié : affichage seul. */
  readonly readonly = input(false);

  readonly save = output<QuestionInput>();
  readonly remove = output<void>();
  readonly imageSelected = output<File>();

  protected readonly types = TYPES;
  protected readonly typeLabels = QUESTION_TYPE_LABELS;

  // Copie modifiable de la question.
  protected readonly type = signal<QuestionType>('SINGLE_CHOICE');
  protected readonly statement = signal('');
  protected readonly explanation = signal('');
  protected readonly choices = signal(EMPTY_CHOICES);
  protected readonly multiple = computed(() => this.type() === 'MULTIPLE_CHOICE');
  protected readonly trueFalse = computed(() => this.type() === 'TRUE_FALSE');
  protected readonly hint = computed(() =>
    this.multiple() ? 'Cochez TOUTES les bonnes réponses (au moins une).'
      : this.trueFalse() ? "Cliquez sur la bonne réponse : Vrai ou Faux."
        : 'Cliquez sur le rond pour désigner la bonne réponse.');

  /** Mêmes règles que le backend (QuestionRules.java), pour prévenir avant l'envoi. */
  // [EXPLICATION] Vérifie la question avant l'envoi, avec les mêmes règles que le backend
  // (QuestionRules.java) : énoncé rempli, pas de réponse vide ni en double, bon nombre de bonnes réponses.
  protected readonly problem = computed(() => {
    const texts = this.choices().map((c) => c.text.trim().toLowerCase());
    const correct = this.choices().filter((c) => c.correct).length;
    if (!this.statement().trim()) return "L'énoncé est obligatoire.";
    if (texts.includes('')) return 'Une réponse est vide.';
    if (new Set(texts).size !== texts.length) return 'Deux réponses sont identiques.';
    if (this.multiple() ? correct < 1 : correct !== 1) return this.multiple() ? 'Cochez au moins une bonne réponse.' : 'Choisissez la bonne réponse.';
    return '';
  });

  /** Modifié par rapport à la version enregistrée ? */
  protected readonly dirty = computed(() => {
    const q = this.question();
    return !q || JSON.stringify(this.value()) !== JSON.stringify(toInput(q));
  });

  constructor() {
    // (Ré)initialise le formulaire quand la question change (après un enregistrement par exemple).
    effect(() => this.reset());
  }

  /** Changer de type : Vrai/Faux impose ses deux réponses ; « une réponse » ne garde qu'une bonne réponse. */
  // [EXPLICATION] Changement de type : Vrai/Faux impose ses 2 réponses ; « une bonne réponse » n'en garde
  // qu'une.
  protected changeType(type: QuestionType): void {
    if (type === 'TRUE_FALSE') {
      this.choices.set(TRUE_FALSE_CHOICES);
    } else if (this.trueFalse()) {
      this.choices.set(EMPTY_CHOICES);
    } else if (type === 'SINGLE_CHOICE') {
      const first = Math.max(0, this.choices().findIndex((c) => c.correct));
      this.choices.update((list) => list.map((c, i) => ({ ...c, correct: i === first })));
    }
    this.type.set(type);
  }

  /** Plusieurs réponses : on coche / décoche ; sinon : une seule bonne réponse. */
  protected toggleCorrect(index: number): void {
    this.choices.update((list) => list.map((c, i) =>
      this.multiple() ? (i === index ? { ...c, correct: !c.correct } : c) : { ...c, correct: i === index }));
  }

  protected setText(index: number, text: string): void {
    this.choices.update((list) => list.map((c, i) => (i === index ? { ...c, text } : c)));
  }

  protected addChoice(): void {
    this.choices.update((list) => [...list, { text: '', correct: false }]);
  }

  protected removeChoice(index: number): void {
    const wasCorrect = this.choices()[index].correct;
    this.choices.update((list) => list.filter((_, i) => i !== index));
    if (wasCorrect && !this.multiple()) this.toggleCorrect(0); // il faut toujours une bonne réponse
  }

  protected pickImage(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (file) this.imageSelected.emit(file);
  }

  // [EXPLICATION] Bouton Enregistrer / Ajouter : envoie la question à la page (save.emit).
  protected submit(): void {
    this.save.emit(this.value());
    if (!this.question()) this.reset(); // formulaire de création vidé après l'ajout
  }

  private value(): QuestionInput {
    return {
      type: this.type(),
      statement: this.statement().trim(),
      explanation: this.explanation().trim() || null,
      choices: this.choices().map((c) => ({ text: c.text.trim(), correct: c.correct })),
    };
  }

  private reset(): void {
    const q = this.question();
    this.type.set(q?.type ?? 'SINGLE_CHOICE');
    this.statement.set(q?.statement ?? '');
    this.explanation.set(q?.explanation ?? '');
    this.choices.set(q ? toInput(q).choices : EMPTY_CHOICES);
  }
}

function toInput(q: Question): QuestionInput {
  return {
    type: q.type ?? 'SINGLE_CHOICE',
    statement: q.statement,
    explanation: q.explanation,
    choices: q.choices.map((c) => ({ text: c.text, correct: c.correct })),
  };
}
