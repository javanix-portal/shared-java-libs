package com.javanix.portal.identity.autoconfigure;

import com.javanix.portal.identity.AccountEndpoints;
import com.javanix.portal.identity.CurrentUserProvider;
import com.javanix.portal.identity.PortalAccountManager;
import com.javanix.portal.identity.PortalAccountStore;
import com.javanix.portal.identity.PortalAccounts;
import com.javanix.portal.identity.PortalProperties;
import java.time.Clock;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.resilience.annotation.EnableResilientMethods;
import org.springframework.session.FindByIndexNameSessionRepository;

/** Creates the common account and caller services when an app supplies its local account store. */
@AutoConfiguration(
        afterName = "org.springframework.boot.data.jpa.autoconfigure.DataJpaRepositoriesAutoConfiguration",
        beforeName = "com.javanix.portal.identity.autoconfigure.PortalIdentityAutoConfiguration")
@ConditionalOnClass(FindByIndexNameSessionRepository.class)
@ConditionalOnBean(PortalAccountStore.class)
@EnableResilientMethods
@EnableConfigurationProperties(PortalProperties.class)
public class PortalAccountAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean(PortalAccounts.class)
    PortalAccountManager portalAccountManager(PortalAccountStore accounts,
            FindByIndexNameSessionRepository<?> sessions, ApplicationEventPublisher events, Clock clock) {
        return new PortalAccountManager(accounts, sessions, events, clock);
    }

    @Bean
    @ConditionalOnMissingBean(CurrentUserProvider.class)
    CurrentUserProvider currentUserProvider(PortalAccountStore accounts, PortalProperties portal, Clock clock) {
        return new CurrentUserProvider(accounts, portal.security().accountCacheTtl(), clock);
    }

    @Bean
    @ConditionalOnMissingBean(AccountEndpoints.class)
    @ConditionalOnBean(PortalAccountManager.class)
    @ConditionalOnClass(name = "jakarta.servlet.http.HttpSession")
    AccountEndpoints accountEndpoints(CurrentUserProvider currentUser, PortalAccountManager accounts, Clock clock) {
        return new AccountEndpoints(currentUser, accounts, clock);
    }
}
