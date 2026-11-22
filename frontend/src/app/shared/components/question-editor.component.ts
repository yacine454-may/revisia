import { Component, computed, effect, input, output, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatRadioModule } from '@angular/material/radio';
import { MatTooltipModule } from '@angular/material/tooltip';
import { QuestionInput, TeacherQuestion } from '../../core/models';

interface EditableChoice { text: string; correct: boolean; }

/**
 * [FRONTEND - composant web n°2] Éditeur d'une question pendant la relecture : énoncé, réponses,
 * bonne réponse (bouton radio), explication, image. Sert aussi à CRÉER une question (question = null).
 * Il ne parle pas au backend : il émet "save" / "remove" / "imageSelected", la page parente appelle l'API.
 */
@Component({
  selector: 'app-question-editor',
  imports: [MatCardModule, MatFormFieldModule, MatInputModule, MatRadioModule, MatButtonModule, MatIconModule,
    MatChipsModule, MatTooltipModule],
  template: `
    <mat-card appearance="outlined" class="editor" [class.dirty]="dirty()">
      <mat-card-header>
        <mat-card-title>
          {{ question() ? 'Question ' + index() : 'Nouvelle question' }}
          @if (question()?.aiGenerated) {
            <span class="origin ai" matTooltip="Proposée par l'IA : à vérifier"><mat-icon inline>auto_awesome</mat-icon> IA</span>
          } @else if (question()) {
            <span class="origin" matTooltip="Écrite ou modifiée par l'enseignant"><mat-icon inline>person</mat-icon> Enseignant</span>
          }
        </mat-card-title>
      </mat-card-header>
      <mat-card-content>
        @if (question()?.imageUrl) { <img class="illustration" [src]="question()!.imageUrl" alt="Illustration de la question" /> }

        <mat-form-field appearance="outline" class="full">
          <mat-label>Énoncé</mat-label>
          <textarea matInput rows="2" [value]="statement()" (input)="statement.set(value($event))"></textarea>
        </mat-form-field>

        <mat-radio-group [value]="correctIndex()" (change)="setCorrect($event.value)" aria-label="Bonne réponse">
          @for (choice of choices(); track $index) {
            <div class="choice" [class.correct]="choice.correct">
              <mat-radio-button [value]="$index" matTooltip="Bonne réponse" />
              <mat-form-field appearance="outline" class="grow" subscriptSizing="dynamic">
                <mat-label>Réponse {{ $index + 1 }}</mat-label>
                <input matInput [value]="choice.text" (input)="setChoiceText($index, value($event))" />
              </mat-form-field>
              <button mat-icon-button (click)="removeChoice($index)" [disabled]="choices().length <= 2"
                      aria-label="Supprimer cette réponse"><mat-icon>close</mat-icon></button>
            </div>
          }
        </mat-radio-group>
        <button mat-button (click)="addChoice()" [disabled]="choices().length >= 6"><mat-icon>add</mat-icon> Ajouter une réponse</button>

        <mat-form-field appearance="outline" class="full top">
          <mat-label>Explication (affichée à l'étudiant après correction)</mat-label>
          <textarea matInput rows="2" [value]="explanation()" (input)="explanation.set(value($event))"></textarea>
        </mat-form-field>
        @if (problem()) { <p class="problem"><mat-icon inline>warning</mat-icon> {{ problem() }}</p> }
      </mat-card-content>
      <mat-card-actions align="end">
        @if (question()) {
          <label class="image-btn" mat-button>
            <mat-icon>image</mat-icon> Image
            <input type="file" accept="image/png,image/jpeg,image/webp,image/gif" hidden (change)="pickImage($event)" />
          </label>
          <button mat-button class="danger" (click)="remove.emit()"><mat-icon>delete</mat-icon> Supprimer</button>
        }
        <button mat-flat-button (click)="submit()" [disabled]="!!problem() || (!dirty() && !!question())">
          <mat-icon>save</mat-icon> {{ question() ? 'Enregistrer' : 'Ajouter' }}
        </button>
      </mat-card-actions>
    </mat-card>
  `,
  styles: `
    .editor { margin-bottom: 16px; }
    .editor.dirty { border-color: var(--mat-sys-primary); }
    .full { width: 100%; } .top { margin-top: 12px; } .grow { flex: 1; }
    .choice { display: flex; align-items: center; gap: 4px; margin-bottom: 6px; }
    .choice.correct input { font-weight: 500; }
    .origin { margin-left: 10px; font-size: 12px; padding: 2px 8px; border-radius: 10px; background: #eceff1; vertical-align: middle; }
    .origin.ai { background: #ede7f6; color: #4527a0; }
    .illustration { max-height: 160px; max-width: 100%; border-radius: 6px; margin-bottom: 12px; }
    .problem { color: #e65100; margin: 0; }
    .danger { color: #b71c1c; }
    .image-btn { display: inline-flex; align-items: center; gap: 4px; cursor: pointer; padding: 0 12px; }
  `,
})
export class QuestionEditorComponent {
  readonly question = input<TeacherQuestion | null>(null);
  readonly index = input<number>(1);

  readonly save = output<QuestionInput>();
  readonly remove = output<void>();
  readonly imageSelected = output<File>();

  protected readonly statement = signal('');
  protected readonly explanation = signal('');
  protected readonly choices = signal<EditableChoice[]>([]);
  protected readonly correctIndex = computed(() => this.choices().findIndex((c) => c.correct));

  /** Mêmes règles que le backend (QuestionRules.java), pour prévenir l'enseignant avant l'envoi. */
  protected readonly problem = computed(() => {
    if (!this.statement().trim()) return "L'énoncé est obligatoire.";
    if (this.choices().some((c) => !c.text.trim())) return 'Une réponse est vide.';
    const texts = this.choices().map((c) => c.text.trim().toLowerCase());
    if (new Set(texts).size !== texts.length) return 'Deux réponses sont identiques.';
    if (this.correctIndex() < 0) return 'Choisissez la bonne réponse (bouton rond).';
    return '';
  });

  protected readonly dirty = computed(() => {
    const q = this.question();
    if (!q) return true;
    return q.statement !== this.statement() || (q.explanation ?? '') !== this.explanation()
      || JSON.stringify(q.choices.map((c) => ({ text: c.text, correct: c.correct }))) !== JSON.stringify(this.choices());
  });

  constructor() {
    // (Ré)initialise le formulaire quand la question change (après un enregistrement par exemple).
    effect(() => this.reset(this.question()));
  }

  protected value(event: Event): string {
    return (event.target as HTMLInputElement).value;
  }

  protected setCorrect(index: number): void {
    this.choices.update((list) => list.map((c, i) => ({ ...c, correct: i === index })));
  }

  protected setChoiceText(index: number, text: string): void {
    this.choices.update((list) => list.map((c, i) => (i === index ? { ...c, text } : c)));
  }

  protected addChoice(): void {
    this.choices.update((list) => [...list, { text: '', correct: false }]);
  }

  protected removeChoice(index: number): void {
    this.choices.update((list) => list.filter((_, i) => i !== index));
  }

  protected pickImage(event: Event): void {
    const file = (event.target as HTMLInputElement).files?.[0];
    if (file) this.imageSelected.emit(file);
  }

  protected submit(): void {
    this.save.emit({
      statement: this.statement().trim(),
      explanation: this.explanation().trim() || null,
      choices: this.choices().map((c) => ({ text: c.text.trim(), correct: c.correct })),
    });
    if (!this.question()) this.reset(null); // formulaire de création vidé après ajout
  }

  private reset(q: TeacherQuestion | null): void {
    this.statement.set(q?.statement ?? '');
    this.explanation.set(q?.explanation ?? '');
    this.choices.set(q ? q.choices.map((c) => ({ text: c.text, correct: c.correct }))
      : [{ text: '', correct: true }, { text: '', correct: false }, { text: '', correct: false }, { text: '', correct: false }]);
  }
}
