<#import "template.ftl" as layout>
<#assign emailActionConfirmation = message?has_content && message.summary == msg("confirmExecutionOfActions") && requiredActions?? && requiredActions?seq_contains("VERIFY_EMAIL") && actionUri?? && actionUri?has_content>
<#assign emailVerificationSuccess = message?has_content && message.type == "success" && ((message.summary == msg("emailVerifiedMessage") && messageHeader?? && messageHeader == msg("emailVerifiedMessageHeader")) || (execution?? && execution == "VERIFY_EMAIL" && message.summary == msg("accountUpdatedMessage")))>
<@layout.registrationLayout displayMessage=false; section>
    <#if section = "header">
        <#if emailActionConfirmation>
            Verify your email
        <#elseif emailVerificationSuccess>
            Email verified!
        <#elseif messageHeader??>
            ${kcSanitize(msg("${messageHeader}"))?no_esc}
        <#else>
            ${message.summary}
        </#if>
    <#elseif section = "form">
        <#if emailActionConfirmation>
            <div class="delivflow-info-message">
                <p class="instruction">Continue to complete email verification for your DelivFlow account.</p>
                <a class="pf-v5-c-button pf-m-primary delivflow-primary-action" href="${actionUri}">Continue</a>
            </div>
        <#elseif emailVerificationSuccess>
            <div class="delivflow-info-message">
                <span class="delivflow-success-icon" aria-hidden="true">
                    <svg viewBox="0 0 24 24" role="presentation">
                        <path d="m5 12 4 4L19 6"></path>
                    </svg>
                </span>
                <p class="instruction">Your email address has been successfully verified. Your DelivFlow account is ready.</p>
                <#if pageRedirectUri?has_content>
                    <a class="pf-v5-c-button pf-m-primary delivflow-primary-action" href="${pageRedirectUri}">Back to DelivFlow</a>
                <#elseif client?? && client.baseUrl?has_content>
                    <a class="pf-v5-c-button pf-m-primary delivflow-primary-action" href="${client.baseUrl}">Back to DelivFlow</a>
                </#if>
            </div>
        <#else>
            <div id="kc-info-message">
                <p class="instruction">${message.summary}<#if requiredActions??><#list requiredActions>: <b><#items as reqActionItem>${kcSanitize(msg("requiredAction.${reqActionItem}"))?no_esc}<#sep>, </#sep></#items></b></#list></#if></p>
                <#if !(skipLink??)>
                    <#if pageRedirectUri?has_content>
                        <p><a href="${pageRedirectUri}">${msg("backToApplication")}</a></p>
                    <#elseif actionUri?has_content>
                        <p><a href="${actionUri}">${msg("proceedWithAction")}</a></p>
                    <#elseif client?? && client.baseUrl?has_content>
                        <p><a href="${client.baseUrl}">${msg("backToApplication")}</a></p>
                    </#if>
                </#if>
            </div>
        </#if>
    </#if>
</@layout.registrationLayout>
