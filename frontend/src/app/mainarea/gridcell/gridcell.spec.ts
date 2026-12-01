import { ComponentFixture, TestBed } from '@angular/core/testing';

import { Gridcell } from './gridcell';

describe('Gridcell', () => {
  let component: Gridcell;
  let fixture: ComponentFixture<Gridcell>;

  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [Gridcell],
    }).compileComponents();

    fixture = TestBed.createComponent(Gridcell);
    component = fixture.componentInstance;
    fixture.componentRef.setInput('coordinate', { x: 0, y: 0 });
    fixture.componentRef.setInput('allowedDirections', new Set());
    fixture.componentRef.setInput('package', null);
    await fixture.whenStable();
  });

  it('should create', () => {
    expect(component).toBeTruthy();
  });
});
