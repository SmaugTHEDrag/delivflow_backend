package com.example.delivflow.keycloak;

import org.junit.jupiter.api.Test;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.models.IdentityProviderModel;
import org.keycloak.models.IdentityProviderSyncMode;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GooglePartialNameNormalizerMapperTest {

    private final GooglePartialNameNormalizerMapper mapper = new GooglePartialNameNormalizerMapper();

    private static BrokeredIdentityContext newContext() {
        IdentityProviderModel idp = new IdentityProviderModel();
        idp.setAlias("google");
        idp.setProviderId("google");
        idp.setEnabled(true);
        return new BrokeredIdentityContext("google-sub-123", idp);
    }

    @Test
    void preservesBothNamesWhenBothArePresent() {
        BrokeredIdentityContext context = newContext();
        context.setFirstName("Nguyen");
        context.setLastName("Van");

        mapper.preprocessFederatedIdentity(null, null, null, context);

        assertEquals("Nguyen", context.getFirstName());
        assertEquals("Van", context.getLastName());
    }

    @Test
    void copiesFirstNameToLastNameWhenOnlyFirstNameIsPresent() {
        BrokeredIdentityContext context = newContext();
        context.setFirstName("An");

        mapper.preprocessFederatedIdentity(null, null, null, context);

        assertEquals("An", context.getFirstName());
        assertEquals("An", context.getLastName());
        assertEquals("An", context.getUserAttribute("lastName"));
    }

    @Test
    void copiesLastNameToFirstNameWhenOnlyLastNameIsPresent() {
        BrokeredIdentityContext context = newContext();
        context.setLastName("Binh");

        mapper.preprocessFederatedIdentity(null, null, null, context);

        assertEquals("Binh", context.getFirstName());
        assertEquals("Binh", context.getLastName());
        assertEquals("Binh", context.getUserAttribute("firstName"));
    }

    @Test
    void leavesBothEmptyWhenNeitherNameIsPresent() {
        BrokeredIdentityContext context = newContext();

        mapper.preprocessFederatedIdentity(null, null, null, context);

        assertNull(context.getFirstName());
        assertNull(context.getLastName());
        assertNull(context.getUserAttribute("firstName"));
        assertNull(context.getUserAttribute("lastName"));
    }

    @Test
    void readsFromUserAttributesWhenDirectFieldsAreBlank() {
        BrokeredIdentityContext context = newContext();
        context.setFirstName("   ");
        context.setUserAttribute("firstName", "An");

        mapper.preprocessFederatedIdentity(null, null, null, context);

        assertEquals("An", context.getLastName());
        assertEquals("An", context.getUserAttribute("lastName"));
    }

    @Test
    void supportsImportSyncModeOnlyAndTargetsGoogle() {
        assertEquals("google-partial-name-normalizer", mapper.getId());
        assertEquals(1, mapper.getCompatibleProviders().length);
        assertEquals("google", mapper.getCompatibleProviders()[0]);
        assertTrue(mapper.supportsSyncMode(IdentityProviderSyncMode.IMPORT));
        assertFalse(mapper.supportsSyncMode(IdentityProviderSyncMode.LEGACY));
        assertFalse(mapper.supportsSyncMode(IdentityProviderSyncMode.FORCE));
    }
}
