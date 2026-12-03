import { NgModule } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterModule } from '@angular/router';
import { CollectionListComponent } from './collection-list/collection-list.component';
import { CollectionFormComponent } from './collection-form/collection-form.component';

@NgModule({
  declarations: [CollectionListComponent, CollectionFormComponent],
  imports: [
    CommonModule,
    FormsModule,
    RouterModule.forChild([
      { path: '', component: CollectionListComponent },
      { path: 'nova', component: CollectionFormComponent },
      { path: ':id/editar', component: CollectionFormComponent }
    ])
  ]
})
export class CollectionsModule {}
