package com.example.delivflow.keycloak;

import org.keycloak.broker.provider.AbstractIdentityProviderMapper;
import org.keycloak.broker.provider.BrokeredIdentityContext;
import org.keycloak.models.IdentityProviderMapperModel;
import org.keycloak.models.IdentityProviderSyncMode;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.keycloak.provider.ProviderConfigProperty;

import java.util.List;

/**
 * Normalizes partial Google firstName/lastName during initial broker login
 * (before {@code idp-review-profile} evaluates required User Profile fields).
 *
 * <ul>
 *   <li>Both present: preserve both.</li>
 *   <li>Only firstName present: copy firstName to lastName.</li>
 *   <li>Only lastName present: copy lastName to firstName.</li>
 *   <li>Neither present: leave both empty.</li>
 * </ul>
 *
 * Supports only {@code IMPORT} sync mode and leaves
 * {@code updateBrokeredUser} as a no-op so returning users' manual profile
 * edits are never overwritten.
 */
public class GooglePartialNameNormalizerMapper extends AbstractIdentityProviderMapper {

    public static final String PROVIDER_ID = "google-partial-name-normalizer";
    private static final String[] COMPATIBLE_PROVIDERS = new String[]{"google"};

    @Override
    public String getId() {
        return PROVIDER_ID;
    }

    @Override
    public String[] getCompatibleProviders() {
        return COMPATIBLE_PROVIDERS;
    }

    @Override
    public String getDisplayCategory() {
        return "Attribute Importer";
    }

    @Override
    public String getDisplayType() {
        return "Google Partial Name Normalizer";
    }

    @Override
    public String getHelpText() {
        return "Copies the available firstName or lastName into the missing field during initial Google broker login without overwriting valid names or returning users.";
    }

    @Override
    public List<ProviderConfigProperty> getConfigProperties() {
        return List.of();
    }

    @Override
    public boolean supportsSyncMode(IdentityProviderSyncMode syncMode) {
        return syncMode == IdentityProviderSyncMode.IMPORT;
    }

    @Override
    public void preprocessFederatedIdentity(
            KeycloakSession session,
            RealmModel realm,
            IdentityProviderMapperModel mapperModel,
            BrokeredIdentityContext context) {
        if (context == null) {
            return;
        }
        String firstName = resolveName(context.getFirstName(), context.getUserAttribute("firstName"));
        String lastName = resolveName(context.getLastName(), context.getUserAttribute("lastName"));

        if (firstName != null && lastName != null) {
            return;
        }
        if (firstName != null) {
            context.setLastName(firstName);
            context.setUserAttribute("lastName", firstName);
        } else if (lastName != null) {
            context.setFirstName(lastName);
            context.setUserAttribute("firstName", lastName);
        }
    }

    private static String resolveName(String direct, String attribute) {
        String normalizedDirect = trimToNull(direct);
        return normalizedDirect != null ? normalizedDirect : trimToNull(attribute);
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
