import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { MaterialListComponent } from './material-list/material-list.component';
import { MaterialFormComponent } from './material-form/material-form.component';

@NgModule({
  declarations: [MaterialListComponent, MaterialFormComponent],
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterModule.forChild([
      { path: '', component: MaterialListComponent },
      { path: 'novo', component: MaterialFormComponent },
      { path: 'editar/:id', component: MaterialFormComponent },
    ])
  ]
})
export class MaterialsModule {}
