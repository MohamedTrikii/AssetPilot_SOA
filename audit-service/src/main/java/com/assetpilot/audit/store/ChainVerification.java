package com.assetpilot.audit.store;

/**
 * Résultat de la vérification de la chaîne.
 *
 * @param firstInvalidSequence 0 si la chaîne est intacte
 * @param headHash             hash de la dernière entrée vérifiée (vide si journal vide)
 */
public record ChainVerification(boolean valid, long checkedCount, long firstInvalidSequence,
                                String reason, String headHash) {

    static ChainVerification ok(long checked, String headHash) {
        return new ChainVerification(true, checked, 0, "", headHash);
    }

    static ChainVerification broken(long checked, long sequence, String reason, String headHash) {
        return new ChainVerification(false, checked, sequence, reason, headHash);
    }
}
