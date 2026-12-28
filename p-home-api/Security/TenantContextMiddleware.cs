using PHome.Api.Data;

namespace PHome.Api.Security;

public sealed class TenantContextMiddleware(
    RequestDelegate next,
    ILogger<TenantContextMiddleware> logger)
{
    private const string TenantHeader = "X-PHome-Tenant";

    public async Task InvokeAsync(HttpContext httpContext, TenantContext tenantContext)
    {
        if (!httpContext.Request.Headers.TryGetValue(TenantHeader, out var tenantValue) ||
            !Guid.TryParse(tenantValue.FirstOrDefault(), out var tenantId))
        {
            logger.LogWarning("Tenant context is missing or invalid for {Path}", httpContext.Request.Path);
            httpContext.Response.StatusCode = StatusCodes.Status400BadRequest;
            await httpContext.Response.WriteAsJsonAsync(new
            {
                error = "Tenant context is required",
                header = TenantHeader
            });
            return;
        }

        tenantContext.SetTenantId(tenantId);
        httpContext.Items[TenantHeader] = tenantId;
        await next(httpContext);
    }
}
