import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { MovementListComponent } from './movement-list/movement-list.component';

@NgModule({
  declarations: [MovementListComponent],
  imports: [
    CommonModule,
    FormsModule,
    RouterModule.forChild([{ path: '', component: MovementListComponent }])
  ]
})
export class MovementsModule {}
