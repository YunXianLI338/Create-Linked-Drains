package com.minecraft.linkeddrains.content.drains;

/**
 * Access to the insertion flag of a {@code SmartFluidTankBehaviour}, implemented by
 * {@code SmartFluidTankBehaviourMixin}.
 *
 * <p>Kept outside the mixin package on purpose: Mixin forbids direct references to classes
 * living in a package declared by a mixin config.</p>
 */
public interface LinkedTankAccess {

    boolean linkeddrains$isInsertionAllowed();
}
